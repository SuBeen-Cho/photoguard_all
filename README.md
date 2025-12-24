# 📸 PhotoGuard - 이미지 변조 방지 앱

AI 기반 이미지 보호 안드로이드 앱입니다. 사진을 촬영하거나 선택하면 자동으로 AI 서버에 전송하여 보호 노이즈를 삽입합니다. 또한 Meitu 스타일 보정 기능을 통해 아름다운 필터 효과를 적용할 수 있습니다.

---

## 📋 목차

1. [프로젝트 개요](#프로젝트-개요)
2. [주요 기능](#주요-기능)
3. [시스템 요구사항](#시스템-요구사항)
4. [설치 가이드](#설치-가이드)
5. [사용 방법](#사용-방법)
6. [문제 해결](#문제-해결)
7. [프로젝트 구조](#프로젝트-구조)

---

## 프로젝트 개요

**PhotoGuard**는 Stable Diffusion 같은 AI 이미지 편집 모델로부터 이미지를 보호하는 프로젝트입니다. 

### 이 앱이 하는 일

1. **이미지 보호**: 사진에 미세한 보호 노이즈를 추가하여 AI가 이미지를 편집하지 못하도록 방지합니다.
2. **Meitu 스타일 보정**: 6가지 아름다운 필터 스타일을 적용하여 사진을 예술 작품처럼 변신시킵니다.

### 왜 필요한가요?

- **개인정보 보호**: AI가 당신의 사진을 무단으로 편집하는 것을 방지합니다.
- **저작권 보호**: 사진이 AI 모델에 의해 변조되는 것을 막습니다.
- **예술적 효과**: Meitu 스타일 보정으로 사진을 더 아름답게 만들 수 있습니다.

---

## 주요 기능

### ✅ 기본 기능

1. **사진 촬영/선택**: 카메라로 촬영하거나 갤러리에서 선택
2. **자동 서버 전송**: 선택한 이미지를 자동으로 서버에 전송
3. **AI 이미지 보호 처리**: PhotoGuard 알고리즘으로 보호 노이즈 삽입
4. **보호된 이미지 다운로드**: 처리된 이미지를 앱으로 다운로드
5. **갤러리에 저장**: 보호된 이미지를 갤러리에 자동 저장
6. **원본 이미지 자동 삭제**: 보호된 이미지 저장 후 원본 자동 삭제

### ✨ Meitu 보정 기능

1. **6가지 필터 스타일**: 눈내리는밤, 모네풍, 필름노와르, 수채화, 파스텔드림, 빈티지필름
2. **얼굴 보호**: MediaPipe로 얼굴을 감지하여 얼굴은 유지하고 배경만 스타일 적용
3. **PhotoGuard 통합**: 보정 후에도 자동으로 보호 처리
4. **사용자 선택**: 보호 적용 여부를 선택할 수 있음

---

## 시스템 요구사항

### 안드로이드 앱

- **Android 버전**: Android 7.0 (API 24) 이상
- **권한**: 카메라, 갤러리 접근 권한 필요
- **인터넷**: Wi-Fi 또는 모바일 데이터 연결 필요

### 서버 (PC)

#### 필수 요구사항

| 항목 | 최소 요구사항 | 권장 사양 |
|------|-------------|----------|
| **Python** | 3.8 이상 | 3.10 이상 |
| **RAM** | 4GB | 8GB 이상 |
| **디스크** | 2GB 여유 공간 | 10GB 이상 |
| **운영체제** | Windows 10, macOS, Linux | 최신 버전 |

#### PhotoGuard API 사용 시 (고급 기능)

| 항목 | 최소 요구사항 | 권장 사양 |
|------|-------------|----------|
| **GPU** | RTX 2060 (6GB VRAM) | RTX 3080 이상 (10GB+ VRAM) |
| **RAM** | 8GB | 16GB 이상 |
| **CUDA** | 11.3 이상 | 11.8 이상 |
| **디스크** | 10GB (모델 다운로드) | 20GB 이상 |

#### Meitu 보정 기능 사용 시

| 항목 | 최소 요구사항 | 권장 사양 |
|------|-------------|----------|
| **GPU** | RTX 2060 (6GB VRAM) | RTX 3080 이상 (10GB+ VRAM) |
| **RAM** | 8GB | 16GB 이상 |
| **CUDA** | 11.3 이상 | 11.8 이상 |
| **디스크** | 15GB (모델 다운로드) | 30GB 이상 |

**참고**: GPU가 없어도 CPU로 실행 가능하지만 매우 느립니다 (이미지당 수 분 소요).

---

## 설치 가이드

### 1단계: Python 설치 확인

**Windows에서**:
1. `Win + R` 키를 누릅니다
2. `cmd`를 입력하고 Enter를 누릅니다
3. 명령 프롬프트 창에서 다음 명령어를 입력합니다:
   ```bash
   python --version
   ```
4. Python 3.8 이상이 표시되어야 합니다

**Mac에서**:
1. `Cmd + Space` 키를 누릅니다
2. `터미널`을 입력하고 Enter를 누릅니다
3. 터미널 창에서 다음 명령어를 입력합니다:
   ```bash
   python3 --version
   ```
4. Python 3.8 이상이 표시되어야 합니다

**Python이 설치되어 있지 않은 경우**:
- [Python 공식 사이트](https://www.python.org/downloads/)에서 다운로드
- 설치 시 "Add Python to PATH" 옵션을 반드시 체크하세요!

---

### 2단계: 서버 폴더로 이동

**Windows에서**:
```bash
cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
```

**Mac/Linux에서**:
```bash
cd ~/AndroidStudioProjects/PhotoguardApp/server
```

**참고**: 실제 경로는 프로젝트가 저장된 위치에 따라 다를 수 있습니다.

---

### 3단계: 서버 라이브러리 설치

#### 옵션 A: 기본 설치 (간단한 테스트용)

기본적인 이미지 보호 기능만 사용하려면:

```bash
pip install -r requirements.txt
```

**설치 시간**: 약 1-2분

**포함된 기능**:
- ✅ 기본 이미지 보호 (간단한 노이즈 추가)
- ✅ 서버 실행
- ❌ 실제 PhotoGuard API (고급 보호 기능)
- ❌ Meitu 보정 기능
- ❌ MediaPipe 얼굴 감지

**참고**: Meitu 보정 기능을 사용하려면 옵션 B (전체 설치)를 선택하거나 MediaPipe를 별도로 설치해야 합니다.

#### 옵션 B: 전체 설치 (모든 기능 사용)

실제 PhotoGuard API와 Meitu 보정 기능을 사용하려면:

```bash
pip install -r requirements-full.txt
```

**설치 시간**: 약 10-30분 (인터넷 속도에 따라 다름)

**포함된 기능**:
- ✅ 실제 PhotoGuard API (고급 보호 기능)
- ✅ Meitu 보정 기능
- ✅ MediaPipe 얼굴 감지
- ✅ Stable Diffusion Inpainting

**주의사항**:
- PyTorch 등 큰 라이브러리를 다운로드하므로 시간이 오래 걸립니다
- GPU가 있는 경우 CUDA 버전에 맞는 PyTorch를 설치해야 합니다

#### MediaPipe 별도 설치 (얼굴 감지 기능용)

Meitu 보정 기능의 얼굴 감지를 사용하려면 MediaPipe를 별도로 설치해야 할 수 있습니다:

```bash
pip install mediapipe
```

**설치 확인**:
```bash
python -c "import mediapipe; print('MediaPipe 설치 성공:', mediapipe.__version__)"
```

**Windows에서 문제가 발생하는 경우**:

1. **Visual C++ Redistributable 설치**:
   - [Microsoft Visual C++ Redistributable](https://aka.ms/vs/17/release/vc_redist.x64.exe) 다운로드 및 설치
   - 재부팅 후 다시 시도

2. **Protobuf 버전 충돌 해결**:
   ```bash
   pip uninstall protobuf
   pip install protobuf==3.20.3
   pip install mediapipe
   ```

**Python 버전 확인**:
- MediaPipe는 Python 3.8-3.11을 지원합니다
- Python 3.12 이상인 경우 Python 3.11로 다운그레이드하거나 가상환경 사용

**자세한 문제 해결 방법**: `server/MEDIAPIPE_TROUBLESHOOTING.md` 파일 참고

#### GPU 사용 시 추가 설정

**CUDA 버전 확인**:
```bash
nvidia-smi
```

**CUDA 11.8용 PyTorch 설치**:
```bash
pip install torch torchvision --index-url https://download.pytorch.org/whl/cu118 --upgrade
```

**CUDA 12.1용 PyTorch 설치**:
```bash
pip install torch torchvision --index-url https://download.pytorch.org/whl/cu121 --upgrade
```

**CPU만 사용하는 경우** (매우 느림, 권장하지 않음):
```bash
pip install torch torchvision --index-url https://download.pytorch.org/whl/cpu --upgrade
```

---

### 4단계: HuggingFace 인증 (전체 설치 시 필수)

Meitu 보정 기능을 사용하려면 HuggingFace 계정이 필요합니다.

#### 4-1: HuggingFace 계정 생성

1. [HuggingFace 웹사이트](https://huggingface.co/) 방문
2. "Sign Up" 버튼 클릭
3. 이메일로 계정 생성

#### 4-2: 토큰 생성

1. [HuggingFace 토큰 설정 페이지](https://huggingface.co/settings/tokens) 방문
2. "New token" 버튼 클릭
3. 토큰 이름 입력 (예: "photoguard-app")
4. 권한은 "Read"로 설정 (기본값)
5. "Generate token" 클릭
6. 생성된 토큰 복사 (예: `hf_xxxxxxxxxxxxxxxxxxxxxxxxxxxxx`)

**중요**: 토큰을 한 번만 볼 수 있으므로 복사해두세요!

#### 4-3: HuggingFace 로그인

터미널에서 다음 명령어를 실행합니다:

```bash
huggingface-cli login
```

1. 위 명령어를 입력하고 Enter를 누릅니다
2. 복사한 토큰을 붙여넣고 Enter를 누릅니다
3. "Login successful" 메시지가 표시되면 성공입니다

**참고**: `huggingface-cli`가 설치되어 있지 않은 경우:
```bash
pip install huggingface_hub
```

---

### 5단계: 서버 실행

서버 폴더에서 다음 명령어를 실행합니다:

```bash
python main.py
```

**성공 메시지**:
```
INFO:     Uvicorn running on http://0.0.0.0:8000 (Press CTRL+C to quit)
INFO:     Started server process
INFO:     Waiting for application startup.
INFO:     Application startup complete.
```

**확인 방법**:
1. 웹 브라우저를 엽니다
2. 주소창에 `http://localhost:8000` 입력
3. JSON 응답이 표시되면 성공입니다!

**중요**: 서버 창을 닫지 마세요! 계속 실행되어야 앱이 작동합니다.

**서버 중지**: 명령 프롬프트 창에서 `Ctrl + C`를 누릅니다

---

### 6단계: PC IP 주소 확인

안드로이드 앱이 서버에 연결하려면 PC의 IP 주소가 필요합니다.

#### Windows에서

1. `Win + R` 키를 누릅니다
2. `cmd`를 입력하고 Enter를 누릅니다
3. 명령 프롬프트에서 다음 명령어를 입력합니다:
   ```bash
   ipconfig
   ```
4. "IPv4 주소"를 찾습니다 (예: `192.168.0.100`)

#### Mac/Linux에서

1. 터미널을 엽니다
2. 다음 명령어를 입력합니다:
   ```bash
   ifconfig
   ```
3. "inet" 주소를 찾습니다 (예: `192.168.0.100`)

**중요**: 이 IP 주소를 기억해두세요! 다음 단계에서 사용합니다.

---

### 7단계: Android Studio 설치

#### 7-1: Android Studio 다운로드

1. [Android Studio 공식 사이트](https://developer.android.com/studio) 방문
2. "Download Android Studio" 버튼 클릭
3. 운영체제에 맞는 버전 다운로드

#### 7-2: Android Studio 설치

**Windows에서**:
1. 다운로드한 설치 파일 실행
2. 설치 마법사를 따라 진행
3. "Standard" 설치 옵션 선택

**Mac에서**:
1. 다운로드한 DMG 파일 열기
2. Android Studio를 Applications 폴더로 드래그

#### 7-3: Android Studio 첫 실행

1. Android Studio 실행
2. "Welcome to Android Studio" 화면에서 "More Actions" → "SDK Manager" 클릭
3. "SDK Platforms" 탭에서 최신 Android 버전 체크
4. "SDK Tools" 탭에서 다음 항목 체크:
   - Android SDK Build-Tools
   - Android SDK Platform-Tools
   - Android Emulator
5. "Apply" 클릭하여 설치

**설치 시간**: 약 10-30분 (인터넷 속도에 따라 다름)

---

### 8단계: 프로젝트 열기

1. Android Studio 실행
2. "Open" 또는 "Open an Existing Project" 클릭
3. `PhotoguardApp` 폴더 선택
4. "OK" 클릭

**첫 실행 시**:
- Gradle 동기화가 자동으로 시작됩니다
- 약 5-10분 소요될 수 있습니다
- "Gradle sync completed" 메시지가 표시되면 완료입니다

---

### 9단계: 서버 주소 설정

1. Android Studio에서 프로젝트 열기
2. 왼쪽 파일 트리에서 다음 경로로 이동:
   ```
   app → src → main → java → com → example → photoguardapp
   ```
3. `RetrofitClient.kt` 파일을 엽니다
4. 다음 줄을 찾습니다:
   ```kotlin
   const val BASE_URL = "http://localhost:8000"
   ```
5. `localhost`를 6단계에서 확인한 PC IP 주소로 변경합니다:
   ```kotlin
   const val BASE_URL = "http://192.168.0.100:8000"  // 실제 IP 주소로 변경
   ```
6. 파일 저장 (`Ctrl + S` 또는 `Cmd + S`)

**중요**: 
- PC와 안드로이드 폰이 같은 Wi-Fi 네트워크에 연결되어 있어야 합니다
- 방화벽이 포트 8000을 막고 있지 않은지 확인하세요

---

### 10단계: 안드로이드 폰 연결

#### 옵션 A: 실제 안드로이드 폰 사용 (권장)

**10-1: 개발자 옵션 활성화**

1. 폰의 "설정" 앱 열기
2. "휴대전화 정보" 또는 "디바이스 정보" 찾기
3. "빌드 번호" 찾기
4. "빌드 번호"를 7번 빠르게 탭
5. "개발자가 되었습니다!" 메시지 확인

**10-2: USB 디버깅 활성화**

1. 설정 → "개발자 옵션" 열기
2. "USB 디버깅" 토글 켜기
3. 확인 팝업에서 "확인" 클릭

**10-3: USB 케이블로 PC 연결**

1. USB 케이블로 폰과 PC 연결
2. 폰에서 "USB 디버깅 허용" 팝업 → "허용" 클릭
3. "항상 이 컴퓨터에서 허용" 체크 (선택사항)

**확인**: Android Studio 상단 툴바에 폰 모델명이 표시되면 성공!

#### 옵션 B: 에뮬레이터 사용

1. Android Studio에서 "Tools" → "Device Manager" 클릭
2. "Create Device" 클릭
3. 원하는 기기 선택 (예: Pixel 5)
4. 시스템 이미지 선택 (최신 버전 권장)
5. "Finish" 클릭하여 에뮬레이터 생성
6. 에뮬레이터 실행

**참고**: 에뮬레이터는 실제 폰보다 느릴 수 있습니다.

---

### 11단계: 앱 실행

1. Android Studio 상단 툴바에서 연결된 기기 확인
2. ▶️ "Run" 버튼 클릭 (또는 `Shift + F10`)
3. 앱이 설치되고 실행됩니다

**첫 실행 시**:
- "사진 및 미디어 파일" 권한 요청 → "허용" 클릭
- "카메라" 권한 요청 → "허용" 클릭

**완료!** 앱이 실행됩니다! 🎉

---

## 사용 방법

### 기본 이미지 보호 기능

1. **앱 실행**: PhotoGuard 앱 열기
2. **사진 선택**: "📷 사진 촬영/선택" 버튼 클릭
3. **촬영 또는 선택**:
   - "📷 카메라로 촬영": 카메라로 직접 촬영
   - "🖼️ 갤러리에서 선택": 갤러리에서 기존 사진 선택
4. **자동 처리**: 이미지가 자동으로 서버에 전송되어 보호 처리됩니다
5. **완료 대기**: 처리 완료까지 약 5초~1분 소요
6. **결과 확인**: 갤러리에서 "PhotoGuard_보호됨_..." 파일 확인

### Meitu 스타일 보정 기능

1. **사진 선택**: 먼저 사진을 촬영하거나 선택합니다
2. **보정 버튼 클릭**: "✨ Meitu 보정" 버튼이 표시되면 클릭
3. **필터 선택**: 스피너에서 원하는 필터 선택
   - 눈내리는밤: 겨울 밤, 눈이 내리는 로맨틱한 분위기
   - 모네풍: 인상주의 화가의 부드러운 터치
   - 필름노와르: 1940년대 고전 영화 스타일
   - 수채화: 투명하고 섬세한 수채화 효과
   - 파스텔드림: 동화 같은 파스텔 톤
   - 빈티지필름: 1990년대 필름 카메라 느낌
4. **보호 옵션**: "🔒 PhotoGuard 보호 적용" 체크박스로 보호 여부 선택
5. **처리 시작**: 자동으로 처리 시작
6. **완료 대기**: 처리 완료까지 약 10초~2분 소요 (GPU 사용 시)
7. **결과 확인**: 갤러리에서 "Meitu_보정_..." 파일 확인

---

## 문제 해결

### 서버가 실행되지 않음

**오류 메시지**: `ModuleNotFoundError: No module named 'fastapi'`

**해결 방법**:
1. 서버 폴더로 이동:
   ```bash
   cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
   ```
2. pip 업그레이드:
   ```bash
   pip install --upgrade pip
   ```
3. 라이브러리 재설치:
   ```bash
   pip install -r requirements.txt
   ```

### Python 버전 오류

**오류 메시지**: `Python 3.7 이하`

**해결 방법**:
1. [Python 다운로드 페이지](https://www.python.org/downloads/) 방문
2. Python 3.10 이상 다운로드 및 설치
3. 설치 시 "Add Python to PATH" 옵션 체크

### 앱이 서버에 연결되지 않음

**확인 사항** (순서대로 확인):

1. ✅ **서버가 실행 중인가요?**
   - 브라우저에서 `http://localhost:8000` 접속 확인
   - JSON 응답이 표시되어야 합니다

2. ✅ **PC와 폰이 같은 Wi-Fi에 연결되어 있나요?**
   - PC와 폰 모두 같은 Wi-Fi 네트워크에 연결되어 있어야 합니다

3. ✅ **BASE_URL이 PC IP 주소로 변경되었나요?**
   - `RetrofitClient.kt` 파일에서 `localhost`가 IP 주소로 변경되었는지 확인

4. ✅ **PC IP 주소가 올바른가요?**
   - `ipconfig` (Windows) 또는 `ifconfig` (Mac/Linux)로 다시 확인

5. ✅ **방화벽이 포트 8000을 막고 있지 않나요?**
   - Windows: "Windows Defender 방화벽" 설정에서 포트 8000 허용
   - Mac: "시스템 환경설정" → "보안 및 개인 정보 보호" → "방화벽" 설정 확인

### GPU 메모리 부족 오류

**오류 메시지**: `CUDA out of memory`

**해결 방법**:
1. 이미지 크기를 줄입니다 (512x512 권장)
2. 배치 크기를 줄입니다
3. 다른 프로그램을 종료하여 GPU 메모리 확보

### HuggingFace 인증 오류

**오류 메시지**: `Token is invalid` 또는 `401 Unauthorized`

**해결 방법**:
1. HuggingFace 토큰이 올바른지 확인
2. 토큰이 만료되지 않았는지 확인
3. 다시 로그인:
   ```bash
   huggingface-cli login
   ```

### 앱이 크래시됨

**해결 방법**:
1. Android Studio의 "Logcat" 창에서 오류 메시지 확인
2. 앱 권한이 모두 허용되었는지 확인
3. 서버가 정상적으로 실행 중인지 확인
4. 앱을 완전히 종료하고 다시 실행

---

## 프로젝트 구조

```
PhotoguardApp/
├── app/                                    # 안드로이드 앱
│   ├── src/main/
│   │   ├── java/com/example/photoguardapp/
│   │   │   ├── MainActivity.kt            # 메인 액티비티
│   │   │   ├── ApiService.kt               # API 서비스 인터페이스
│   │   │   ├── ApiModels.kt               # API 응답 모델
│   │   │   └── RetrofitClient.kt          # Retrofit 클라이언트
│   │   ├── res/
│   │   │   └── layout/
│   │   │       └── activity_main.xml      # 메인 레이아웃
│   │   └── AndroidManifest.xml            # 앱 매니페스트
│   └── build.gradle.kts                    # 앱 빌드 설정
│
├── server/                                  # FastAPI 서버
│   ├── main.py                             # 서버 메인 파일
│   ├── photoguard_api.py                   # PhotoGuard API 구현
│   ├── meitu_processor.py                  # Meitu 보정 처리
│   ├── requirements.txt                    # 기본 의존성
│   ├── requirements-full.txt               # 전체 의존성
│   ├── uploads/                            # 업로드된 이미지 (자동 생성)
│   ├── results/                            # 처리 결과 (자동 생성)
│   └── static/                              # 정적 파일 (자동 생성)
│
└── 문서/
    ├── README.md                            # 이 파일 (전체 가이드)
    ├── 앱_파이프라인_구조.md                 # 앱 동작 흐름 설명
    ├── 미투_스타일_보정.md                   # Meitu 보정 기능 설명
    └── PhotoGuard와_일반_노이즈_삽입의_차이점.md  # 보호 방식 비교
```

---

## 기술 스택

### 안드로이드 앱

- **언어**: Kotlin
- **네트워크**: Retrofit (HTTP 통신)
- **이미지 로딩**: Glide
- **비동기 처리**: Kotlin Coroutines
- **최소 SDK**: API 24 (Android 7.0)

### 서버

- **프레임워크**: FastAPI
- **언어**: Python 3.8+
- **이미지 처리**: Pillow, NumPy
- **AI 모델**: PyTorch, Transformers, Diffusers
- **얼굴 감지**: MediaPipe
- **서버 실행**: Uvicorn

---

## 참고 자료

### PhotoGuard 관련

- **논문**: [PhotoGuard: Defending Against Diffusion-Based Image Manipulation](https://arxiv.org/abs/2302.06588)
- **GitHub**: https://github.com/MadryLab/photoguard
- **블로그**: https://gradientscience.org/photoguard

### 개발 도구

- **Android Studio**: https://developer.android.com/studio
- **Python**: https://www.python.org/
- **FastAPI**: https://fastapi.tiangolo.com/
- **PyTorch**: https://pytorch.org/

---

## 라이선스

이 프로젝트는 교육 목적으로 제작되었습니다.

---

## 추가 문서

더 자세한 정보는 다음 문서를 참고하세요:

- **[앱 파이프라인 구조.md](앱_파이프라인_구조.md)**: 앱의 전체 동작 흐름을 단계별로 설명
- **[미투 스타일 보정.md](미투_스타일_보정.md)**: Meitu 보정 기능의 상세 설명
- **[PhotoGuard와 일반 노이즈 삽입의 차이점.md](PhotoGuard와_일반_노이즈_삽입의_차이점.md)**: 보호 방식의 차이점 설명

---

**문제가 있으면 위의 문제 해결 섹션을 참고하거나 이슈를 등록하세요!** 🚀
