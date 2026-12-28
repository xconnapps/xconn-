package com.xconn.noorqurantv;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

/**
 * Phone remote-control server (v1.10.4).
 *
 * A tiny HTTP server on the local network only, started explicitly from
 * the «التحكم والتحميل بالهاتف» screen. The phone scans a QR containing
 * this receiver's LAN address plus a random pairing token, or opens the
 * address manually and types the 6-digit PIN shown on the TV. No command
 * is executed without the correct token; the PIN only exchanges for the
 * token and locks for a minute after 5 wrong tries. The server stops on
 * explicit stop, on app exit, or after 2 hours without any activity
 * (commands, state polling or sync all count as activity).
 *
 * v1.10.4 local link: the phone app pairs with IP + PIN (/api/pair),
 * then polls playback state (/api/state) and exchanges favorites /
 * resume positions / prayer settings (/api/sync) with the token.
 * Credentials can be persisted by the app so a paired phone keeps
 * working across server restarts until an explicit stop clears them.
 *
 * v1.10.27 (Ali): more than one phone may link to one screen so
 * several people can follow the recitation/tracking at once.
 * The FIRST actively connected phone controls; later phones are
 * viewers (state/tracking only, no commands, no sync merge).
 * When the controller disconnects (explicit leave) or goes
 * silent, control passes to the next connected phone in order.
 * A phone identifies itself with a persistent client id ("c");
 * legacy clients without one are identified by LAN IP, and the
 * browser control page uses a per-page id with a heartbeat.
 *
 * Pure Java (no Android imports) so the logic can be unit-tested on a PC.
 */
public final class RemoteServer {
    public interface Listener {
        /** action: up/down/left/right/ok/back/playpause/volup/voldown/search/seekfwd/seekback/play; arg for search, and for play "recitationCode|surah". */
        void onCommand(String action, String arg);
        /** A phone paired / sent a command; ip is the phone address. */
        void onClient(String ip);
        /** Playback state payload for the phone app (key=value lines). */
        String onStateRequest();
        /** Merge the phone sync payload; return the merged payload. */
        String onSyncRequest(String payload);
    }

    public static final int PORT = 8899;
    private static final long IDLE_STOP_MS = 2L * 60L * 60L * 1000L;

    private final Listener listener;
    private final SecureRandom random = new SecureRandom();
    private volatile ServerSocket socket;
    private Thread thread;
    private volatile boolean running = false;
    private volatile String token = "";
    private volatile String pin = "";
    private volatile String localIp = "";
    // v1.10.12: start/stop/ensureCredentials used to be
    // synchronized on the server itself, so the UI thread opening
    // the QR screen could block behind a background start()
    // (interface enumeration + bind) until the system killed the
    // app. Locks are now narrow and never held across network I/O
    // that the UI thread can wait on.
    private final Object credLock = new Object();
    private final Object startLock = new Object();
    private volatile long lastActivityMs = 0;
    private volatile String lastClientIp = "";
    private int pinFailures = 0;
    // Multi-phone registry: client id -> presence, in join order.
    private static final long CLIENT_ACTIVE_MS = 20000L;
    private static final int MAX_CLIENTS = 16;
    private static final class Client {
        String id, ip;
        long joinedSeq, lastSeenMs;
    }
    private final java.util.LinkedHashMap<String, Client> clients =
            new java.util.LinkedHashMap<>();
    private long clientSeq = 0;
    private final java.util.concurrent.Semaphore clientSlots =
            new java.util.concurrent.Semaphore(8);
    private long pinLockedUntilMs = 0;

    public RemoteServer(Listener listener) { this(listener, "", ""); }

    /** savedToken/savedPin: persisted credentials to reuse (may be empty). */
    public RemoteServer(Listener listener, String savedToken, String savedPin) {
        this.listener = listener;
        this.token = savedToken == null ? "" : savedToken;
        this.pin = normalizeDigits(savedPin == null ? "" : savedPin);
    }

    /** Generate token/PIN without touching the network (safe on any thread). */
    public void ensureCredentials() {
        if (!token.isEmpty() && !pin.isEmpty()) return;
        synchronized (credLock) {
            if (token.isEmpty()) token = randomToken();
            // Locale.US: PIN is always English digits 0-9, never
            // Arabic-Indic, whatever the UI/device language (Ali).
            if (pin.isEmpty()) pin = String.format(java.util.Locale.US,
                    "%06d", random.nextInt(1000000));
        }
    }

    /**
     * Bind and start accepting. MUST be called off the Android main
     * thread: creating a ServerSocket on the UI thread throws
     * NetworkOnMainThreadException (a RuntimeException, not an
     * IOException) on a real receiver, which closed the app the
     * moment the phone-control screen opened (v1.10.10 fix).
     * Never throws: any failure returns false.
     */
    public boolean start() {
        if (running) return true;
        synchronized (startLock) {
            if (running) return true;
            ServerSocket s = null;
            try {
                localIp = detectLocalIp();
                ensureCredentials();
                pinFailures = 0;
                pinLockedUntilMs = 0;
                lastClientIp = "";
                s = new ServerSocket(PORT);
                s.setReuseAddress(true);
            } catch (Throwable e) {
                try { if (s != null) s.close(); } catch (Throwable ignored) {}
                running = false;
                return false;
            }
            socket = s;
            running = true;
        }
        lastActivityMs = System.currentTimeMillis();
        thread = new Thread(new Runnable() {
            @Override public void run() { acceptLoop(); }
        }, "xconn-remote");
        thread.setDaemon(true);
        thread.start();
        return true;
    }

    /** Stop; clearCredentials=true also invalidates paired phones.
     *  Never blocks the caller (safe on the UI thread). */
    public void stop(boolean clearCredentials) {
        running = false;
        synchronized (this) { clients.clear(); }
        if (clearCredentials) { token = ""; pin = ""; }
        ServerSocket s = socket;
        socket = null;
        if (s != null) {
            try { s.close(); } catch (Throwable ignored) {}
        }
    }

    public void stop() { stop(false); }

    public boolean isRunning() { return running; }
    public String pin() { return pin; }
    public String token() { return token; }
    public String localIp() { return localIp; }
    public String lastClientIp() { return lastClientIp; }
    /** URL encoded in the pairing QR (LAN address + random token). */
    public String pairingUrl() {
        return "http://" + localIp + ":" + PORT + "/?k=" + token;
    }
    /** Address the user can type manually, then enter the PIN. */
    public String manualUrl() {
        return "http://" + localIp + ":" + PORT + "/";
    }
    public boolean idleExpired() {
        return running && System.currentTimeMillis() - lastActivityMs > IDLE_STOP_MS;
    }

    private String randomToken() {
        byte[] b = new byte[12];
        random.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte v : b) sb.append(String.format(java.util.Locale.US, "%02x", v & 0xff));
        return sb.toString();
    }

    /** First site-local IPv4 of an up, non-loopback interface (wlan/eth preferred). */
    public static String detectLocalIp() {
        String fallback = "";
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        String name = ni.getName().toLowerCase();
                        if (name.startsWith("wlan") || name.startsWith("eth")
                                || name.startsWith("en")) return a.getHostAddress();
                        if (fallback.isEmpty()) fallback = a.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {}
        return fallback.isEmpty() ? "127.0.0.1" : fallback;
    }

    /** Register/refresh a client; returns its role, or "" if full. */
    private synchronized String touchClient(String id, String ip) {
        long now = System.currentTimeMillis();
        pruneClients(now);
        String cid = (id == null || id.trim().isEmpty())
                ? "ip:" + ip : id.trim();
        if (cid.length() > 80) cid = cid.substring(0, 80);
        Client c = clients.get(cid);
        if (c == null) {
            if (clients.size() >= MAX_CLIENTS) return "";
            c = new Client();
            c.id = cid;
            c.joinedSeq = ++clientSeq;
            clients.put(cid, c);
        }
        c.ip = ip;
        c.lastSeenMs = now;
        return roleOf(cid);
    }
    private synchronized void pruneClients(long now) {
        java.util.Iterator<Client> it = clients.values().iterator();
        while (it.hasNext())
            if (now - it.next().lastSeenMs > CLIENT_ACTIVE_MS) it.remove();
    }
    private synchronized String roleOf(String cid) {
        pruneClients(System.currentTimeMillis());
        for (Client c : clients.values())
            return c.id.equals(cid) ? "controller" : "viewer";
        return "viewer";
    }
    private synchronized int clientPosition(String cid) {
        pruneClients(System.currentTimeMillis());
        int pos = 0;
        for (Client c : clients.values()) {
            pos++;
            if (c.id.equals(cid)) return pos;
        }
        return pos + 1;
    }
    public synchronized int clientCount() {
        pruneClients(System.currentTimeMillis());
        return clients.size();
    }
    public synchronized String controllerIp() {
        pruneClients(System.currentTimeMillis());
        for (Client c : clients.values()) return c.ip == null ? "" : c.ip;
        return "";
    }
    private synchronized void removeClient(String id, String ip) {
        String cid = (id == null || id.trim().isEmpty())
                ? "ip:" + ip : id.trim();
        clients.remove(cid);
    }
    private String clientIdOf(Map<String, String> params, String ip) {
        String id = params.get("c");
        return (id == null || id.trim().isEmpty()) ? "ip:" + ip : id.trim();
    }

    private void acceptLoop() {
        while (running) {
            try {
                ServerSocket ss = socket;
                if (ss == null) break;
                final Socket client = ss.accept();
                // v1.10.11: cap concurrent client threads — unbounded
                // thread-per-connection could exhaust a low-RAM box.
                if (!clientSlots.tryAcquire()) {
                    try { client.close(); } catch (Throwable ignored) {}
                    continue;
                }
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        try { handle(client); }
                        catch (Throwable ignored) {}
                        finally { clientSlots.release(); }
                    }
                }, "xconn-remote-client");
                t.setDaemon(true);
                try { t.start(); }
                catch (Throwable e) {
                    clientSlots.release();
                    try { client.close(); } catch (Throwable ignored) {}
                }
            } catch (Throwable e) {
                if (running) {
                    try { Thread.sleep(200); } catch (InterruptedException ignored) {}
                }
            }
        }
    }

    private void handle(Socket client) {
        try {
            client.setSoTimeout(5000);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
            String requestLine = in.readLine();
            if (requestLine == null || requestLine.length() > 8192) { client.close(); return; }
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) { client.close(); return; }
            String method = parts[0];
            String target = parts[1];
            int contentLength = 0;
            String line;
            int headerLines = 0;
            while ((line = in.readLine()) != null && !line.isEmpty()) {
                if (++headerLines > 64 || line.length() > 8192) {
                    client.close(); return;
                }
                if (line.toLowerCase().startsWith("content-length:")) {
                    try { contentLength = Integer.parseInt(line.substring(15).trim()); }
                    catch (NumberFormatException ignored) {}
                }
            }
            String body = "";
            if (contentLength > 0 && contentLength <= 262144) {
                char[] buf = new char[contentLength];
                int read = 0;
                while (read < contentLength) {
                    int n = in.read(buf, read, contentLength - read);
                    if (n < 0) break;
                    read += n;
                }
                body = new String(buf, 0, read);
            }
            String path = target;
            Map<String, String> params = new HashMap<>();
            int q = target.indexOf('?');
            if (q >= 0) {
                path = target.substring(0, q);
                parseParams(target.substring(q + 1), params);
            }
            if ("POST".equals(method)) parseParams(body, params);
            String clientIp = client.getInetAddress() != null
                    ? client.getInetAddress().getHostAddress() : "";
            String response;
            int status = 200;
            String contentType = "text/html; charset=utf-8";
            if ("/api/pair".equals(path) && "POST".equals(method)) {
                contentType = "text/plain; charset=utf-8";
                if (System.currentTimeMillis() < pinLockedUntilMs) {
                    status = 429;
                    response = "locked";
                } else if (!pin.isEmpty() && pin.equals(normalizeDigits(params.get("pin")))) {
                    pinFailures = 0;
                    lastActivityMs = System.currentTimeMillis();
                    lastClientIp = clientIp;
                    String role = touchClient(params.get("c"), clientIp);
                    if (listener != null) listener.onClient(clientIp);
                    // New phones send a client id and get their
                    // role; legacy phones get the bare token as
                    // before, so old pairing never breaks.
                    response = (params.get("c") == null
                            || params.get("c").trim().isEmpty())
                            ? token
                            : token + "\nrole=" + role
                                    + "\nclients=" + clientCount()
                                    + "\nposition=" + clientPosition(
                                            clientIdOf(params, clientIp));
                } else {
                    if (++pinFailures >= 5) {
                        pinLockedUntilMs = System.currentTimeMillis() + 60000L;
                        pinFailures = 0;
                    }
                    status = 403;
                    response = "forbidden";
                }
            } else if ("/api/state".equals(path)) {
                contentType = "text/plain; charset=utf-8";
                if (!tokenOk(params.get("k"))) {
                    status = 403;
                    response = "forbidden";
                } else {
                    lastActivityMs = System.currentTimeMillis();
                    lastClientIp = clientIp;
                    String role = touchClient(params.get("c"), clientIp);
                    if (listener != null) listener.onClient(clientIp);
                    String state = listener != null ? listener.onStateRequest() : "";
                    response = (state == null ? "" : state)
                            + "role=" + role + "\n"
                            + "clients=" + clientCount() + "\n"
                            + "position=" + clientPosition(
                                    clientIdOf(params, clientIp)) + "\n";
                }
            } else if ("/api/sync".equals(path) && "POST".equals(method)) {
                contentType = "text/plain; charset=utf-8";
                if (!tokenOk(params.get("k"))) {
                    status = 403;
                    response = "forbidden";
                } else if (!"controller".equals(
                        touchClient(params.get("c"), clientIp))) {
                    // Viewers follow only: their sync must not
                    // change the screen's settings/favorites.
                    status = 403;
                    response = "viewer";
                } else {
                    lastActivityMs = System.currentTimeMillis();
                    lastClientIp = clientIp;
                    if (listener != null) listener.onClient(clientIp);
                    String merged = listener != null
                            ? listener.onSyncRequest(params.get("data") == null ? "" : params.get("data")) : "";
                    response = merged == null ? "" : merged;
                }
            } else if ("/cmd".equals(path) && "POST".equals(method)) {
                if (!tokenOk(params.get("k"))) {
                    status = 403;
                    response = "forbidden";
                } else if (!"controller".equals(
                        touchClient(params.get("c"), clientIp))) {
                    status = 403;
                    response = "viewer";
                } else {
                    String action = params.get("a");
                    String arg = params.get("q");
                    lastActivityMs = System.currentTimeMillis();
                    lastClientIp = clientIp;
                    if (listener != null) {
                        listener.onClient(clientIp);
                        if (action != null) listener.onCommand(action, arg == null ? "" : arg);
                    }
                    response = "ok";
                }
            } else if ("/api/leave".equals(path) && "POST".equals(method)) {
                contentType = "text/plain; charset=utf-8";
                if (!tokenOk(params.get("k"))) {
                    status = 403;
                    response = "forbidden";
                } else {
                    // Explicit disconnect: control passes at once
                    // to the next connected phone, if any.
                    removeClient(params.get("c"), clientIp);
                    if (listener != null) listener.onClient(clientIp);
                    response = "ok";
                }
            } else if ("/pair".equals(path) && "POST".equals(method)) {
                if (System.currentTimeMillis() < pinLockedUntilMs) {
                    status = 429;
                    response = pinPage(Lang.s("محاولات كثيرة خاطئة؛ انتظر دقيقة ثم حاول مجددًا"));
                } else if (pin != null && !pin.isEmpty() && pin.equals(normalizeDigits(params.get("pin")))) {
                    pinFailures = 0;
                    lastActivityMs = System.currentTimeMillis();
                    lastClientIp = clientIp;
                    touchClient(null, clientIp);
                    if (listener != null) listener.onClient(clientIp);
                    response = controlPage();
                } else {
                    if (++pinFailures >= 5) {
                        pinLockedUntilMs = System.currentTimeMillis() + 60000L;
                        pinFailures = 0;
                    }
                    status = 403;
                    response = pinPage(Lang.s("رمز PIN غير صحيح؛ تأكد من الرقم الظاهر على شاشة الرسيفر"));
                }
            } else if ("/".equals(path)) {
                if (tokenOk(params.get("k"))) {
                    lastActivityMs = System.currentTimeMillis();
                    lastClientIp = clientIp;
                    touchClient(null, clientIp);
                    if (listener != null) listener.onClient(clientIp);
                    response = controlPage();
                } else {
                    response = pinPage("");
                }
            } else {
                status = 404;
                response = "not found";
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            OutputStream out = client.getOutputStream();
            String reason = status == 200 ? "OK" : status == 403 ? "Forbidden"
                    : status == 404 ? "Not Found" : status == 429 ? "Too Many Requests" : "Error";
            String head = "HTTP/1.1 " + status + " " + reason + "\r\n"
                    + "Content-Type: " + contentType + "\r\n"
                    + "Content-Length: " + bytes.length + "\r\n"
                    + "Cache-Control: no-store\r\nConnection: close\r\n\r\n";
            out.write(head.getBytes(StandardCharsets.UTF_8));
            out.write(bytes);
            out.flush();
            client.close();
        } catch (Throwable ignored) {
            try { client.close(); } catch (Throwable ignored2) {}
        }
    }

    /** Accept English and Arabic-Indic digits alike on entry;
     *  the PIN itself is always stored/shown as English 0-9. */
    public static String normalizeDigits(String v) {
        if (v == null) return "";
        StringBuilder sb = new StringBuilder(v.length());
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + c - '\u0660');
            else if (c >= '\u06f0' && c <= '\u06f9') c = (char) ('0' + c - '\u06f0');
            sb.append(c);
        }
        return sb.toString().trim();
    }

    private boolean tokenOk(String k) {
        return k != null && !token.isEmpty() && token.equals(k);
    }

    private static void parseParams(String s, Map<String, String> out) {
        if (s == null || s.isEmpty()) return;
        for (String pair : s.split("&")) {
            int eq = pair.indexOf('=');
            try {
                if (eq > 0) out.put(URLDecoder.decode(pair.substring(0, eq), "UTF-8"),
                        URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
                else if (!pair.isEmpty()) out.put(URLDecoder.decode(pair, "UTF-8"), "");
            } catch (Exception ignored) {}
        }
    }

    private String pinPage(String error) {
        return "<!doctype html><html lang='" + Lang.current() + "' dir='" + (Lang.AR.equals(Lang.current()) ? "rtl" : "ltr") + "'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + Lang.s("<title>xconn نور القرآن - التحكم</title><style>") + css() + "</style></head><body>"
                + Lang.s("<h1>xconn نور القرآن</h1><p>أدخل رمز PIN الظاهر على شاشة الرسيفر</p>")
                + (error.isEmpty() ? "" : "<p class='err'>" + error + "</p>")
                + "<form method='post' action='/pair'>"
                + "<input name='pin' inputmode='numeric' pattern='[0-9]*' maxlength='6' "
                + "placeholder='PIN' autocomplete='off'>"
                + Lang.s("<button type='submit'>اقتران</button></form>")
                + Lang.s("<p class='hint'>يجب أن يكون الهاتف والرسيفر على نفس شبكة الواي فاي</p>")
                + "</body></html>";
    }

    private String controlPage() {
        return "<!doctype html><html lang='" + Lang.current() + "' dir='" + (Lang.AR.equals(Lang.current()) ? "rtl" : "ltr") + "'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + Lang.s("<title>xconn نور القرآن - التحكم بالرسيفر</title><style>") + css() + "</style></head><body>"
                + Lang.s("<h1>xconn نور القرآن</h1><p>التحكم بالرسيفر من هاتفك</p>")
                + "<div class='pad'>"
                + "<span></span><button onclick=\"c('up')\">▲</button><span></span>"
                + (Lang.AR.equals(Lang.current())
                    ? "<button onclick=\"c('right')\">▶</button><button class='ok' onclick=\"c('ok')\">OK</button><button onclick=\"c('left')\">◀</button>"
                    : "<button onclick=\"c('left')\">◀</button><button class='ok' onclick=\"c('ok')\">OK</button><button onclick=\"c('right')\">▶</button>")
                + "<span></span><button onclick=\"c('down')\">▼</button><span></span></div>"
                + Lang.s("<div class='row'><button onclick=\"c('back')\">رجوع</button>")
                + Lang.s("<button onclick=\"c('playpause')\">تشغيل / إيقاف</button></div>")
                + Lang.s("<div class='row'><button onclick=\"c('volup')\">رفع الصوت +</button>")
                + Lang.s("<button onclick=\"c('voldown')\">خفض الصوت −</button></div>")
                + Lang.s("<div class='row'><input id='q' placeholder='اكتب كلمة البحث...'>")
                + Lang.s("<button onclick='search()'>بحث</button></div>")
                + Lang.s("<p class='hint' id='st'>متصل بالرسيفر</p>")
                + "<script>var K='" + token + "';"
                + "var CID='web-'+Math.random().toString(36).slice(2)+Date.now().toString(36);"
                + "var ROLE='';"
                + "function post(a,q){if(ROLE==='viewer')return;"
                + "var b='k='+encodeURIComponent(K)+'&c='+encodeURIComponent(CID)+'&a='+a"
                + "+(q!==undefined?'&q='+encodeURIComponent(q):'');"
                + "fetch('/cmd',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:b})"
                + ".then(function(r){document.getElementById('st').textContent="
                + Lang.s("r.ok?'تم إرسال الأمر':'التحكم عند أول جوال مرتبط؛ أنت تتابع فقط';})")
                + ".catch(function(){document.getElementById('st').textContent="
                + Lang.s("'تعذّر الوصول للرسيفر؛ تأكد من نفس الواي فاي';});}")
                + "function c(a){post(a);}"
                + "function search(){var q=document.getElementById('q').value.trim();if(q)post('search',q);}"
                + "document.getElementById('q').addEventListener('keydown',function(e){if(e.key==='Enter')search();});"
                + "function heartbeat(){fetch('/api/state?k='+encodeURIComponent(K)+'&c='+encodeURIComponent(CID))"
                + ".then(function(r){return r.text();}).then(function(t){"
                + "var m=/role=(\\w+)/.exec(t);var role=m?m[1]:'';"
                + "if(role!==ROLE){ROLE=role;var dis=(role==='viewer');"
                + "var bs=document.querySelectorAll('button,input');"
                + "for(var i=0;i<bs.length;i++)bs[i].disabled=dis;"
                + "document.getElementById('st').textContent=dis?"
                + Lang.s("'أنت تتابع فقط؛ التحكم عند أول جوال مرتبط وينتقل إليك إن انفصل'")
                + ":"
                + Lang.s("'أنت المتحكم بالشاشة الآن'")
                + ";}}).catch(function(){});}"
                + "heartbeat();setInterval(heartbeat,5000);"
                + "window.addEventListener('pagehide',function(){try{navigator.sendBeacon('/api/leave','k='+encodeURIComponent(K)+'&c='+encodeURIComponent(CID));}catch(e){}});"
                + "</script></body></html>";
    }

    private static String css() {
        return "body{background:#050505;color:#F5EFE0;font-family:sans-serif;text-align:center;"
                + "margin:0;padding:20px}h1{color:#E8C97A;font-size:24px}"
                + "button{background:#1c180e;color:#E8C97A;border:2px solid #E8C97A;border-radius:14px;"
                + "font-size:20px;padding:16px 10px;min-height:64px}button:active{background:#E8C97A;color:#0A0700}"
                + ".pad{display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px;max-width:340px;margin:18px auto}"
                + ".ok{font-weight:bold}.row{display:flex;gap:10px;max-width:340px;margin:10px auto}"
                + ".row button{flex:1}input{flex:2;background:#14120E;color:#F5EFE0;border:2px solid #E8C97A;"
                + "border-radius:14px;font-size:18px;padding:14px;text-align:center;width:100%;box-sizing:border-box}"
                + "form{max-width:300px;margin:18px auto;display:grid;gap:10px}"
                + ".hint{color:#C9C2B4;font-size:14px}.err{color:#ff9a8a}";
    }
}
