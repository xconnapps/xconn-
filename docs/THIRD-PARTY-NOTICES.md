# Third-party notices

## ZXing (QR code encoder subset)

The QR codes shown by the «التحكم والتحميل بالهاتف» screen (v1.10.4) are
generated offline inside the app with a vendored subset of the ZXing
core library's QR encoder (`app/src/main/java/com/google/zxing/…`,
from ZXing core 3.5.3, encoder classes and their dependencies only).

ZXing is licensed under the Apache License, Version 2.0.
Copyright © 2007–2023 ZXing authors.

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.

Each vendored source file retains its original copyright/license header.

## Amiri and Amiri Quran fonts

The app's Arabic text (v1.10.4) is set in the Amiri family, bundled in
`app/src/main/assets/fonts/`:

- `AmiriQuran-Regular.ttf` — Amiri Quran, for ayahs, adhkar and duas.
- `Amiri-Regular.ttf` / `Amiri-Bold.ttf` — Amiri, for titles and UI text.

Source: The Amiri Project (https://github.com/aliftype/amiri), via the
Google Fonts repository (https://github.com/google/fonts/tree/main/ofl/amiri
and .../ofl/amiriquran).

Copyright 2010-2022 The Amiri Project Authors.

Licensed under the SIL Open Font License, Version 1.1. The full licence
text is in `docs/Amiri-OFL.txt` and is also available at
https://openfontlicense.org.
