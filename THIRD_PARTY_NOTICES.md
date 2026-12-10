# Third-party notices

## Sora Editor 0.24.4

- Artifact: `io.github.rosemoe:editor:0.24.4`
- Project: https://github.com/Rosemoe/sora-editor
- Documentation: https://project-sora.github.io/sora-editor-docs/
- License: GNU Lesser General Public License, version 2.1 or (at your option) any later version (LGPL-2.1-or-later).
- Copyright: Copyright (C) 2020-2026 Rosemoe.

DroidForge uses Sora Editor as an unmodified third-party Android code-editor dependency. DroidForge does not claim ownership of Sora Editor. The applicable LGPL text is included at `licenses/LGPL-2.1.txt`. The upstream source is available at the project URL above. Any redistribution of the application must retain this notice and comply with the LGPL, including the requirements that apply to relinking/replacing the library and to any modifications made to the library itself.

## Google smali / baksmali

DroidForge uses the following libraries for DEX disassembly and Smali assembly:

- `com.android.tools.smali:smali-baksmali:3.0.10`
- `com.android.tools.smali:smali:3.0.10`

Upstream project: https://github.com/google/smali

The upstream project identifies these artifacts as licensed under the BSD 3-Clause License. DroidForge uses the libraries as dependencies and does not claim ownership of them.

### BSD 3-Clause License

Copyright (c) 2010, Ben Gruver
Copyright (c) Google LLC and contributors

Redistribution and use in source and binary forms, with or without modification, are permitted provided that the following conditions are met:

1. Redistributions of source code must retain the above copyright notice, this list of conditions and the following disclaimer.
2. Redistributions in binary form must reproduce the above copyright notice, this list of conditions and the following disclaimer in the documentation and/or other materials provided with the distribution.
3. Neither the name of the copyright holder nor the names of its contributors may be used to endorse or promote products derived from this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.

## Android APK Signature Library (apksig)

- Artifact: `com.android.tools.build:apksig:8.7.3`
- Upstream project: https://android.googlesource.com/platform/tools/apksig
- License: Apache License 2.0.
- Purpose: APK Signature Scheme v1/v2/v3 signing and APK signature verification.

DroidForge uses the public `ApkSigner` and `ApkVerifier` APIs. The original upstream licence applies; DroidForge does not claim ownership of this dependency.
