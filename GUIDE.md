# 📸 PhotoGuard 완전 가이드 - 따라하기만 하면 됩니다!

이 가이드를 순서대로 따라하시면 PhotoGuard 앱을 완벽하게 실행하고 테스트할 수 있습니다. 모든 명령어와 코드가 포함되어 있어 복사해서 사용하시면 됩니다.

## 📋 목차
1. [준비 사항](#준비-사항)
2. [1단계: 서버 설정 및 실행](#1단계-서버-설정-및-실행)
3. [2단계: Android Studio 프로젝트 설정](#2단계-android-studio-프로젝트-설정)
4. [3단계: 실제 안드로이드 폰 연결 및 테스트](#3단계-실제-안드로이드-폰-연결-및-테스트)
5. [4단계: 오류 확인 및 디버깅](#4단계-오류-확인-및-디버깅)
6. [문제 해결 가이드](#문제-해결-가이드)
7. [에뮬레이터 사용 (선택사항)](#에뮬레이터-사용-선택사항)

---

## ✅ 준비 사항

### 필요한 것들

1. **컴퓨터 (Windows/Mac/Linux)**
   - 최소 8GB RAM 권장
   - 인터넷 연결

2. **Android Studio**
   - 최신 버전 설치 필요
   - [다운로드 링크](https://developer.android.com/studio)

3. **Python 3.8 이상** (3.10+ 권장)
   - 서버 코드는 프로젝트에 포함되어 있습니다
   - `server/` 폴더에 서버 코드가 있습니다

4. **안드로이드 폰 (필수)**
   - 실제 기기 테스트용
   - USB 케이블 (데이터 전송 가능한 케이블)
   - Android 6.0 이상 (API 24+)

---

## 🖥️ 1단계: 서버 설정 및 실행

### 1-1. 서버가 무엇인가요?

**서버**는 앱이 AI 처리를 요청하는 컴퓨터 프로그램입니다. 앱이 이미지를 보내면, 서버가 AI로 처리해서 다시 보내줍니다.

### 1-2. 서버 파일 확인

서버 코드는 프로젝트 폴더 안에 있습니다!

**서버 폴더 위치**:
```
PhotoguardApp/
└── server/
    ├── main.py              (서버 메인 파일)
    ├── requirements.txt     (필요한 라이브러리)
    └── python-version-check.py  (환경 확인 스크립트)
```

**서버 폴더 경로**:
- 전체 경로: `C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server`
- 또는 프로젝트 루트에서 `server` 폴더

### 1-3. Python 설치 확인

**중요**: PhotoGuard 서버는 **Python 3.8 이상**이 필요합니다. (Python 3.10+ 권장)

**Windows에서 확인**:
1. `Win + R` 키 누르기
2. `cmd` 입력 후 Enter
3. 명령 프롬프트에서 다음 입력:
   ```bash
   python --version
   ```
4. Python 버전 확인:
   - ✅ **Python 3.8 이상**: 정상 (예: Python 3.10.0)
   - ❌ **Python 3.7 이하**: 업그레이드 필요
   - 없으면: [Python 다운로드](https://www.python.org/downloads/)

**Mac/Linux에서 확인**:
```bash
python3 --version
```

**Python 버전 호환성**:
- ✅ Python 3.8, 3.9, 3.10, 3.11, 3.12: 지원
- ⚠️ Python 3.7 이하: 지원하지 않음
- 🎯 권장: Python 3.10 이상

### 1-4. 서버 라이브러리 설치

**단계별 설치 방법**:

1. **명령 프롬프트(터미널) 열기**
   - Windows: `Win + R` → `cmd` 입력 → Enter
   - Mac: `Cmd + Space` → `터미널` 입력 → Enter

2. **서버 폴더로 이동**

   **프로젝트 폴더가 `C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp`인 경우**:
   ```bash
   cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
   ```
   
   **또는 프로젝트 루트에서**:
   ```bash
   cd server
   ```
   
   **확인 방법**: `dir` (Windows) 또는 `ls` (Mac/Linux) 명령어로 `main.py` 파일이 보이면 정상입니다.

3. **환경 확인 (선택사항)**

   Python 버전과 필수 모듈을 자동으로 확인:
   ```bash
   python python-version-check.py
   ```
   
   또는:
   ```bash
   python3 python-version-check.py
   ```

4. **필요한 라이브러리 설치**

   **옵션 1: 기본 설치** (간단한 예시 버전 - 처음 테스트 시 권장)
   ```bash
   py -m pip install -r requirements.txt
   ```
   
   **설치되는 라이브러리**:
   - `fastapi`: 웹 프레임워크
   - `uvicorn`: 서버 실행 도구
   - `python-multipart`: 파일 업로드 처리
   - `Pillow`: 이미지 처리
   - `numpy`: 수치 계산
   
   **설치 시간**: 약 1-2분
   
   **옵션 2: 전체 설치** (실제 PhotoGuard API 사용 시)
   ```bash
   py -m pip install -r requirements-full.txt
   ```
   
   ⚠️ **주의**: 전체 설치는 PyTorch 등 큰 라이브러리를 포함하므로 **10-30분** 걸릴 수 있습니다.
   
   **추가 설치되는 라이브러리**:
   - `torch`, `torchvision`: PyTorch (딥러닝)
   - `transformers`, `diffusers`: Stable Diffusion
   - `accelerate`: 모델 가속화
   
   **어떤 것을 선택해야 하나요?**
   - 처음 테스트: **기본 설치** (`requirements.txt`) ✅ 권장
   - 실제 PhotoGuard API 사용: **전체 설치** (`requirements-full.txt`)

5. **설치 중 오류가 발생하면**

   **오류 1: "pip가 인식되지 않습니다"**
   ```bash
   python -m pip install --upgrade pip
   pip install -r requirements.txt
   ```
   
   **오류 2: "권한 오류"**
   ```bash
   pip install --user -r requirements.txt
   ```
   
   **오류 3: "연결 시간 초과"**
   - 인터넷 연결 확인
   - VPN 끄기
   - 다시 시도

### 1-5. 서버 실행

**방법 1: Python 파일로 실행 (권장)**

1. 서버 폴더로 이동 (이미 이동했다면 생략)
   ```bash
   cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
   ```

2. Python 파일 실행:
   ```bash
   python main.py
   ```
   
   **또는**:
   ```bash
   python3 main.py
   ```

**방법 2: uvicorn 명령어로 실행**

```bash
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

**차이점**:
- `python main.py`: 코드에 설정된 대로 실행 (자동 재시작 포함)
- `uvicorn`: 더 세밀한 제어 가능

**성공 메시지 예시**:
```
INFO:     PhotoGuard 서버 시작...
INFO:     업로드 디렉토리: C:\Users\...\server\uploads
INFO:     결과 디렉토리: C:\Users\...\server\results
INFO:     정적 파일 디렉토리: C:\Users\...\server\static
INFO:     Started server process
INFO:     Uvicorn running on http://0.0.0.0:8000 (Press CTRL+C to quit)
INFO:     Application startup complete.
```

**중요**: 이 창을 닫지 마세요! 서버가 계속 실행되어야 합니다.
- 서버를 중지하려면: `Ctrl + C` 누르기
- 서버가 종료되면 앱이 작동하지 않습니다

### 1-6. 서버가 제대로 작동하는지 확인

**테스트 1: 기본 접속 확인**

1. 웹 브라우저 열기 (Chrome, Edge 등)
2. 주소창에 입력: `http://localhost:8000`
3. 다음 응답이 보이면 성공:
   ```json
   {
     "status": "running",
     "message": "PhotoGuard API Server",
     "version": "1.0.0"
   }
   ```

**테스트 2: API 문서 확인**

1. 주소창에 입력: `http://localhost:8000/docs`
2. Swagger UI 문서 페이지가 열리면 성공!
3. 여기서 API를 직접 테스트할 수 있습니다

**테스트 3: 헬스 체크**

1. 주소창에 입력: `http://localhost:8000/health`
2. 다음 응답이 보이면 정상:
   ```json
   {
     "status": "healthy",
     "timestamp": "2024-01-01T12:00:00"
   }
   ```

**모든 테스트가 성공하면 서버가 정상 작동 중입니다!** ✅

### 1-7. 서버 API 직접 테스트 (선택사항)

서버가 제대로 작동하는지 API를 직접 테스트해볼 수 있습니다.

**브라우저에서 테스트**:

1. `http://localhost:8000/docs` 접속
2. **POST /api/photoguard/process** 섹션 찾기
3. **Try it out** 버튼 클릭
4. **file** 필드에서 이미지 파일 선택
5. **request_type**에 "immunize" 입력 (또는 기본값 사용)
6. **Execute** 버튼 클릭
7. 응답 확인:
   ```json
   {
     "request_id": 123456,
     "status": "success",
     "result_path": "/static/protected_123456_20231201_120000.jpg",
     "metadata": {
       "original_size": "1920x1080",
       "protected_size": "1920x1080",
       "processing_time": "0.5s"
     }
   }
   ```

**성공하면**:
- 서버가 정상 작동 중입니다
- 안드로이드 앱에서도 사용할 수 있습니다

**실패하면**:
- 서버 로그 확인 (명령 프롬프트 창)
- 이미지 파일 형식 확인 (JPEG, PNG 등)
- 파일 크기 확인 (너무 크면 실패할 수 있음)

### 1-7-1. 현재 서버의 이미지 처리 방식

**중요**: 현재 서버는 **간단한 노이즈 추가 방식**을 사용합니다.

**현재 동작 방식**:
- 이미지에 작은 노이즈를 추가하여 보호 처리
- 실제 PhotoGuard AI 모델을 사용하지 않음
- 기본적인 동작 테스트를 위한 시뮬레이션

**이것이 문제인가요?**
- ❌ **아니요!** 기본 동작 테스트에는 문제가 없습니다
- ✅ 앱의 전체 흐름(이미지 선택 → 서버 전송 → 처리 → 다운로드 → 저장)이 정상 작동합니다
- ✅ 실제 AI 모델을 나중에 통합할 수 있습니다

**실제 AI 모델 통합**:
- 나중에 실제 PhotoGuard AI 모델을 사용하려면 `server/main.py`의 `apply_photoguard_protection` 함수를 수정하면 됩니다
- 현재는 테스트를 위한 간단한 노이즈 추가 방식으로 충분합니다

### 1-8. 서버 주소 확인 (실제 안드로이드 폰 사용)

**중요**: 실제 안드로이드 폰을 사용하므로 PC의 IP 주소를 확인해야 합니다!

**Windows에서 IP 주소 확인**:
1. `Win + R` → `cmd` 입력
2. 다음 명령어 입력:
   ```bash
   ipconfig
   ```
3. "IPv4 주소" 찾기
   - 예: `192.168.0.100`
4. 이 주소를 사용: `http://192.168.0.100:8000`

**Mac/Linux에서 IP 주소 확인**:
```bash
ifconfig
# 또는
ip addr
```

**서버 주소 변경 방법** (안드로이드 폰 사용 시 필수):
1. 파일 열기: `app/src/main/java/com/example/photoguardapp/RetrofitClient.kt`
2. 다음 줄 찾기:
   ```kotlin
   const val BASE_URL = "http://10.0.2.2:8000"
   ```
3. PC IP 주소로 변경:
   ```kotlin
   const val BASE_URL = "http://192.168.0.100:8000"
   ```
   (위에서 확인한 IP 주소로 변경)
4. 파일 저장 (`Ctrl + S`)
5. 프로젝트 다시 빌드 (`Ctrl + F9`)

### 1-9. 방화벽 설정 (Windows - 실제 기기 사용 시만)

실제 기기에서 접속하려면 방화벽을 열어야 합니다.

1. **Windows 보안** 열기
2. **방화벽 및 네트워크 보호** 클릭
3. **고급 설정** 클릭
4. **인바운드 규칙** → **새 규칙**
5. **포트** 선택 → **다음**
6. **TCP** 선택, **특정 로컬 포트**: `8000` 입력
7. **연결 허용** 선택
8. **모든 프로필** 체크
9. 이름: "PhotoGuard Server" 입력
10. **마침** 클릭

---

## 📱 2단계: Android Studio 프로젝트 설정

### 2-1. Android Studio 열기

1. **Android Studio 실행**
2. **Open** 클릭
3. 프로젝트 폴더 선택:
   ```
   C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp
   ```

### 2-2. 프로젝트 동기화 (Gradle Sync)

**자동 동기화**:
- 프로젝트를 열면 자동으로 시작됩니다
- 하단에 "Gradle Sync" 진행 상황 표시

**수동 동기화**:
1. 상단 메뉴: **File** → **Sync Project with Gradle Files**
2. 또는 상단의 코끼리 아이콘 클릭

**동기화 완료까지 기다리기**:
- 처음에는 5~10분 걸릴 수 있습니다
- 인터넷에서 라이브러리를 다운로드합니다
- "Gradle Sync completed" 메시지가 나올 때까지 기다리세요

### 2-3. 빌드 오류 확인

**오류가 있다면**:

1. **Build** 탭 확인
   - 하단의 "Build" 탭 클릭
   - 빨간색 오류 메시지 확인

2. **일반적인 오류들**:

   **오류 1: "SDK not found"**
   - 해결: **Tools** → **SDK Manager** → 필요한 SDK 설치

   **오류 2: "Gradle sync failed"**
   - 해결: **File** → **Invalidate Caches / Restart**

   **오류 3: "Connection timeout"**
   - 해결: 인터넷 연결 확인, VPN 끄기

### 2-4. 서버 주소 변경 (안드로이드 폰 사용 시 필수)

**중요**: 실제 안드로이드 폰을 사용하므로 PC IP 주소로 변경해야 합니다!

1. 파일 열기:
   ```
   app/src/main/java/com/example/photoguardapp/RetrofitClient.kt
   ```

2. 다음 줄 찾기:
   ```kotlin
   const val BASE_URL = "http://10.0.2.2:8000"
   ```

3. PC IP 주소로 변경:
   ```kotlin
   const val BASE_URL = "http://192.168.0.100:8000"
   ```
   (1-8단계에서 확인한 IP 주소로 변경)

4. 파일 저장 (`Ctrl + S`)

**확인**: 변경한 IP 주소가 올바른지 다시 한 번 확인하세요!

### 2-5. 프로젝트 빌드

**빌드란?** 코드를 앱 파일(APK)로 만드는 과정입니다.

**빌드 방법**:
1. 상단 메뉴: **Build** → **Make Project**
2. 또는 `Ctrl + F9`

**빌드 성공 확인**:
- 하단에 "BUILD SUCCESSFUL" 메시지 표시
- 빌드 시간: 1~3분

---

## 📱 3단계: 실제 안드로이드 폰 연결 및 테스트

이 가이드는 실제 안드로이드 폰을 사용하여 테스트하는 방법입니다.

### 3-1. 개발자 옵션 활성화

**Android 기기에서**:

1. **설정** 앱 열기
2. **휴대전화 정보** (또는 **디바이스 정보**) 찾기
3. **빌드 번호** 찾기
4. **빌드 번호를 7번 연속으로 탭**
   - "개발자가 되었습니다!" 메시지 표시

### 3-2. USB 디버깅 활성화

1. **설정** → **개발자 옵션** (또는 **시스템** → **개발자 옵션**)
2. **USB 디버깅** 켜기
3. 확인 팝업에서 **확인** 클릭

### 3-3. 안드로이드 폰 연결

1. **USB 케이블로 PC와 연결**
   - ⚠️ 중요: 데이터 전송 가능한 케이블 사용 (충전 전용 케이블은 작동하지 않음)
2. 기기에서 **"USB 디버깅 허용"** 팝업 → **허용** 클릭
3. **"이 컴퓨터를 항상 허용"** 체크 (선택사항, 편의를 위해 권장)

### 3-4. 기기 인식 확인

**Android Studio에서**:
1. 상단 툴바의 기기 선택 드롭다운 확인
2. 연결된 기기가 표시되는지 확인
   - 예: "Samsung SM-G973N" 또는 기기 모델명
   - 연결되면 기기 이름이 드롭다운에 표시됩니다

**기기가 보이지 않는다면**:
- USB 케이블 확인 (다른 케이블로 교체해보기)
- USB 드라이버 설치 필요할 수 있음 (삼성, LG 등 제조사별 드라이버)
- 기기에서 USB 디버깅 다시 확인
- USB 연결 모드 확인 (파일 전송 모드로 설정)

### 3-5. PC와 폰이 같은 Wi-Fi에 연결

**중요**: PC와 안드로이드 폰이 같은 Wi-Fi 네트워크에 있어야 합니다!

**확인 방법**:
- PC: Wi-Fi 연결 확인 (설정 → 네트워크 및 인터넷)
- 폰: Wi-Fi 설정에서 같은 네트워크 확인
- 같은 Wi-Fi 이름(SSID)에 연결되어 있어야 함

**같은 Wi-Fi에 연결하는 방법**:
1. PC에서 Wi-Fi 연결 확인
2. 폰에서 같은 Wi-Fi 네트워크 선택
3. 비밀번호 입력하여 연결

### 3-6. 서버 주소 확인 및 변경

**중요**: 실제 안드로이드 폰을 사용하므로 PC IP 주소로 변경해야 합니다!

**1단계: PC IP 주소 확인** (이미 1-8단계에서 확인했다면 생략)

**Windows에서**:
```bash
ipconfig
```
- "IPv4 주소" 찾기 (예: `192.168.0.100`)

**Mac/Linux에서**:
```bash
ifconfig
# 또는
ip addr
```

**2단계: 서버 주소 변경**

1. 파일 열기: `app/src/main/java/com/example/photoguardapp/RetrofitClient.kt`
2. 다음 줄 찾기:
   ```kotlin
   const val BASE_URL = "http://10.0.2.2:8000"
   ```
3. PC IP 주소로 변경:
   ```kotlin
   const val BASE_URL = "http://192.168.0.100:8000"
   ```
   (위에서 확인한 IP 주소로 변경)

4. 파일 저장 (`Ctrl + S`)
5. 프로젝트 다시 빌드 (`Ctrl + F9`)

### 3-7. 방화벽 설정 (Windows)

실제 안드로이드 폰에서 접속하려면 방화벽을 열어야 합니다.

1. **Windows 보안** 열기
2. **방화벽 및 네트워크 보호** 클릭
3. **고급 설정** 클릭
4. **인바운드 규칙** → **새 규칙**
5. **포트** 선택 → **다음**
6. **TCP** 선택, **특정 로컬 포트**: `8000` 입력
7. **연결 허용** 선택
8. **모든 프로필** 체크
9. 이름: "PhotoGuard Server" 입력
10. **마침** 클릭

### 3-8. 앱 실행

1. Android Studio에서 연결된 기기 선택 확인
   - 상단 툴바의 기기 드롭다운에서 폰 모델명 확인
2. **▶️ Run** 버튼 클릭 (또는 `Shift + F10`)
3. 기기에 앱이 설치되고 실행됩니다
   - 설치 시간: 약 10~30초

### 3-9. 첫 실행 시 권한 허용

**권한 요청 팝업이 나타나면**:
1. **"사진 및 미디어 파일"** → **허용** 클릭
2. **"카메라"** → **허용** 클릭

**권한을 거부했다면**:
1. 폰 설정 열기
2. **앱** → **PhotoGuard** → **권한**
3. **카메라**: 허용
4. **사진 및 미디어**: 모든 사진 허용

### 3-10. 앱 테스트

**테스트 순서**:
1. ✅ 앱이 정상적으로 열리는지 확인
2. ✅ "📷 사진 촬영/선택" 버튼 클릭
3. ✅ 갤러리에서 사진 선택 (또는 카메라로 촬영)
4. ✅ 진행 상태 메시지 확인
   - "⏳ 이미지 처리 준비 중..."
   - "⏳ 사진 처리 중 (1/3)..." → "(2/3)..." → "(3/3)..."
5. ✅ 완료 메시지 확인
   - "✓ 보호 완료! 갤러리에 저장됨"
6. ✅ 갤러리에서 보호된 이미지 확인
   - "PhotoGuard_보호됨_..." 파일 확인

**예상 동작**:
- 이미지 선택 후 자동으로 처리 시작
- 서버로 전송 → 처리 → 다운로드 → 저장
- 전체 과정 약 5초~1분 소요

### 3-11. 갤러리에서 결과 확인

1. 폰에서 **갤러리** 앱 열기
2. **PhotoGuard** 폴더 찾기
3. "PhotoGuard_보호됨_..." 파일 확인
4. 이미지가 정상적으로 저장되었는지 확인

---

## 🔍 4단계: 오류 확인 및 디버깅

### 4-1. Logcat이란?

**Logcat**은 앱이 실행되면서 출력하는 로그 메시지를 보는 도구입니다. 오류를 찾는 데 필수적입니다.

### 4-2. Logcat 열기

**Android Studio에서**:
1. 하단의 **Logcat** 탭 클릭
2. 또는 **View** → **Tool Windows** → **Logcat**

### 4-3. Logcat 사용법

**필터 설정**:
1. Logcat 상단의 검색창에 `PhotoGuard` 입력
2. PhotoGuard 앱의 로그만 보이도록 필터링

**로그 레벨 선택**:
- **Verbose**: 모든 로그
- **Debug**: 디버그 로그 (권장)
- **Info**: 정보 로그
- **Warn**: 경고 로그
- **Error**: 오류 로그만

### 4-4. 주요 로그 메시지 확인

**정상 작동 시 로그**:
```
[PhotoGuard] 이미지 선택됨: content://...
[PhotoGuard] 원본 갤러리 저장: content://...
[PhotoGuard] 사본 생성: /data/.../temp_image_1234567890.jpg
[PhotoGuard] 서버 전송 시작...
[PhotoGuard] 서버 응답 성공: /results/protected_image_12345.jpg
[PhotoGuard] 이미지 다운로드 시작: /results/protected_image_12345.jpg
[PhotoGuard] 보호 이미지 갤러리 저장: content://...
[PhotoGuard] 원본 이미지 삭제 성공
[PhotoGuard] 전체 프로세스 완료
```

### 4-5. 오류 로그 확인

**오류가 발생하면 빨간색으로 표시됩니다**

**일반적인 오류들**:

**오류 1: "네트워크 연결 오류"**
```
[PhotoGuard] 서버 전송 실패: java.net.ConnectException: Failed to connect to /192.168.0.100:8000
```
**원인**: 서버가 실행되지 않음 또는 IP 주소가 잘못됨
**해결**: 
1. 서버가 실행 중인지 확인 (`http://localhost:8000`)
2. PC IP 주소가 올바른지 확인 (`ipconfig`)
3. PC와 폰이 같은 Wi-Fi에 연결되어 있는지 확인

**오류 2: "권한 거부"**
```
[PhotoGuard] 갤러리 저장 실패: java.lang.SecurityException: Permission denied
```
**원인**: 저장 권한이 없음
**해결**: 폰 설정 → 앱 → PhotoGuard → 권한 → 모두 허용

**오류 3: "서버 처리 실패"**
```
[PhotoGuard] 서버 오류: {"status": "error", "error": "..."}
```
**원인**: 서버에서 이미지 처리 실패
**해결**: 서버 로그 확인 (명령 프롬프트 창), 이미지 형식 확인

### 4-6. 네트워크 요청 확인

**OkHttp 로깅 확인**:
- Logcat에서 `OkHttp` 검색
- HTTP 요청/응답 내용 확인

**요청 예시**:
```
D/OkHttp: --> POST http://192.168.0.100:8000/api/photoguard/process
D/OkHttp: Content-Type: multipart/form-data
D/OkHttp: <-- 200 OK (5234ms)
D/OkHttp: {"request_id": 12345, "status": "success", ...}
```

### 4-7. 서버 로그 확인

**서버가 실행 중인 명령 프롬프트 창 확인**:
- 요청이 들어오면 로그가 표시됩니다
- 오류 메시지가 있으면 확인

**서버 로그 예시**:
```
INFO:     192.168.0.100:52341 - "POST /api/photoguard/process HTTP/1.1" 200 OK
```

### 4-8. 디버깅 팁

**문제 해결 순서**:
1. ✅ Logcat에서 오류 메시지 확인
2. ✅ 서버가 실행 중인지 확인 (`http://localhost:8000`)
3. ✅ PC와 폰이 같은 Wi-Fi에 연결되어 있는지 확인
4. ✅ PC IP 주소가 올바른지 확인 (`ipconfig`)
5. ✅ 서버 주소(`BASE_URL`)가 올바른지 확인
6. ✅ 권한이 허용되었는지 확인
7. ✅ 방화벽이 포트 8000을 막고 있지 않은지 확인

**디버깅 모드**:
- 앱을 디버그 모드로 실행하면 더 자세한 정보를 볼 수 있습니다
- **Run** → **Debug 'app'** 선택

---

## 🆘 문제 해결 가이드

### 서버 관련 문제

#### 문제 1: 서버가 시작되지 않음

**증상**:
```
ModuleNotFoundError: No module named 'fastapi'
```

**해결 방법**:
```bash
# 1. 서버 폴더로 이동
cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server

# 2. pip 업그레이드
pip install --upgrade pip

# 3. 라이브러리 설치
pip install -r requirements.txt
```

#### 문제 2: 포트 8000이 이미 사용 중

**증상**:
```
ERROR: [Errno 10048] Only one usage of each socket address
```

**해결 방법**:
1. 다른 프로그램이 포트 8000을 사용 중인지 확인
2. `main.py` 파일 열기
3. 마지막 줄 수정:
   ```python
   uvicorn.run("main:app", host="0.0.0.0", port=8001)  # 8000 → 8001로 변경
   ```
4. 안드로이드 앱의 `BASE_URL`도 변경 필요:
   ```kotlin
   const val BASE_URL = "http://10.0.2.2:8001"  // 포트 번호 변경
   ```

#### 문제 3: Python 버전 오류

**증상**:
```
Python 3.7 이하 버전 사용 중
```

**해결 방법**:
1. [Python 다운로드](https://www.python.org/downloads/)
2. Python 3.10 이상 설치
3. 설치 시 "Add Python to PATH" 체크
4. 명령 프롬프트 재시작 후 확인:
   ```bash
   python --version
   ```

#### 문제 4: 라이브러리 설치 실패

**증상**:
```
ERROR: Could not install packages due to an EnvironmentError
```

**해결 방법**:
```bash
# 방법 1: pip 업그레이드
pip install --upgrade pip

# 방법 2: 사용자 디렉토리에 설치
pip install --user -r requirements.txt

# 방법 3: 개별 설치
pip install fastapi uvicorn python-multipart Pillow numpy
```

### Android Studio 관련 문제

#### 문제 5: Gradle Sync 실패

**증상**:
```
Gradle sync failed: Connection timeout
```

**해결 방법**:
1. 인터넷 연결 확인
2. VPN 끄기
3. **File** → **Invalidate Caches / Restart**
4. 다시 시도

#### 문제 6: SDK not found

**증상**:
```
SDK location not found
```

**해결 방법**:
1. **Tools** → **SDK Manager**
2. 필요한 SDK 설치 (API 24 이상)
3. **Apply** 클릭

#### 문제 7: 빌드 실패

**증상**:
```
BUILD FAILED
```

**해결 방법**:
1. **Build** 탭에서 오류 메시지 확인
2. 오류 메시지에 따라 수정
3. **File** → **Invalidate Caches / Restart**
4. 다시 빌드

### 네트워크 관련 문제

#### 문제 8: "네트워크 연결 오류" 메시지

**증상**: 앱에서 "✗ 네트워크 연결 오류" 표시

**해결 방법** (순서대로 확인):
1. ✅ 서버가 실행 중인지 확인 (`http://localhost:8000` 접속)
2. ✅ PC IP 주소가 올바른지 확인 (`ipconfig` 명령어)
3. ✅ `BASE_URL`이 PC IP 주소로 변경되었는지 확인
   ```kotlin
   const val BASE_URL = "http://192.168.0.100:8000"  // PC IP 주소
   ```
4. ✅ PC와 폰이 같은 Wi-Fi에 연결되어 있는지 확인
   - PC와 폰 모두 같은 Wi-Fi 이름(SSID)에 연결되어 있어야 함
5. ✅ 방화벽이 포트 8000을 막고 있지 않은지 확인 (1-9단계 참고)
6. ✅ 서버를 재시작해보기

#### 문제 9: 서버에 연결할 수 없음

**증상**:
```
java.net.UnknownHostException
```

**해결 방법**:
1. PC IP 주소 확인:
   ```bash
   ipconfig  # Windows
   ifconfig  # Mac/Linux
   ```
2. `RetrofitClient.kt`에서 `BASE_URL` 확인
3. 서버가 실행 중인지 확인

### 권한 관련 문제

#### 문제 10: 권한이 필요합니다

**증상**: "✗ 카메라/갤러리 접근 권한 필요" 메시지

**해결 방법**:
1. 에뮬레이터/기기 설정 열기
2. **Apps** → **PhotoGuard** → **Permissions**
3. **카메라**: 허용
4. **사진 및 미디어**: 모든 사진 허용

### 앱 동작 관련 문제

#### 문제 11: 이미지가 갤러리에 저장되지 않음

**증상**: 처리 완료했지만 갤러리에 이미지가 없음

**해결 방법**:
1. 권한이 허용되었는지 확인
2. 갤러리 앱 새로고침
3. **PhotoGuard** 폴더 확인
4. Logcat에서 저장 오류 확인

#### 문제 12: 서버 처리 실패

**증상**: "✗ 서버 처리 실패" 메시지

**해결 방법**:
1. 서버 로그 확인 (명령 프롬프트 창)
2. 이미지 파일 형식 확인 (JPEG, PNG 권장)
3. 이미지 크기 확인 (10MB 이하 권장)
4. 서버를 재시작해보기

---

## ✅ 문제 해결 체크리스트

### 체크리스트 1: 서버 관련

- [ ] Python이 설치되어 있나요? (`python --version`)
- [ ] Python 버전이 3.8 이상인가요?
- [ ] 서버 폴더로 이동했나요? (`cd server`)
- [ ] 서버 라이브러리가 설치되어 있나요? (`pip install -r requirements.txt`)
- [ ] 서버가 실행 중인가요? (`python main.py`)
- [ ] 서버가 정상 작동하는가? (`http://localhost:8000` 접속 확인)
- [ ] API 문서가 보이나요? (`http://localhost:8000/docs`)
- [ ] 서버 로그에 오류가 없나요?
- [ ] 방화벽이 포트 8000을 막고 있지 않나요? (실제 기기 사용 시)
- [ ] 서버 창이 열려 있나요? (서버는 계속 실행되어야 함)

### 체크리스트 2: Android Studio 관련

- [ ] Android Studio가 최신 버전인가요?
- [ ] 프로젝트가 정상적으로 열렸나요?
- [ ] Gradle Sync가 완료되었나요?
- [ ] 프로젝트 빌드가 성공했나요?
- [ ] 필요한 SDK가 설치되어 있나요?

### 체크리스트 3: 네트워크 관련

- [ ] `BASE_URL`이 PC IP 주소로 변경되었나요? (`http://192.168.0.100:8000` 형식)
- [ ] PC와 안드로이드 폰이 같은 Wi-Fi에 연결되어 있나요?
- [ ] PC의 IP 주소가 올바른가요? (`ipconfig`로 확인)
- [ ] 방화벽이 포트 8000을 막고 있지 않나요? (Windows 방화벽 설정 확인)

### 체크리스트 4: 안드로이드 폰 관련

- [ ] 개발자 옵션이 활성화되었나요? (빌드 번호 7번 탭)
- [ ] USB 디버깅이 활성화되었나요?
- [ ] USB 케이블로 PC와 연결되었나요?
- [ ] 기기가 Android Studio에서 인식되나요? (상단 드롭다운에 표시)
- [ ] USB 디버깅 허용 팝업에서 "허용"을 클릭했나요?
- [ ] 앱이 폰에 설치되었나요?

### 체크리스트 5: 권한 관련

- [ ] 카메라 권한이 허용되었나요?
- [ ] 갤러리(저장소) 권한이 허용되었나요?
- [ ] 인터넷 권한이 AndroidManifest.xml에 있나요?

### 체크리스트 6: 앱 동작 관련

- [ ] 앱이 정상적으로 열리나요?
- [ ] 버튼이 클릭되나요?
- [ ] 이미지 선택이 되나요?
- [ ] 진행 상태 메시지가 표시되나요?
- [ ] 서버로 요청이 전송되나요? (Logcat 확인)
- [ ] 서버 응답이 오나요? (Logcat 확인)
- [ ] 보호된 이미지가 갤러리에 저장되나요?

---

## 🎯 단계별 실행 체크리스트

### 처음 시작할 때

1. **서버 실행** ✅
   ```bash
   cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
   pip install -r requirements.txt
   python main.py
   ```
   - 서버가 실행 중인지 확인
   - `http://localhost:8000` 접속 테스트

2. **Android Studio 열기** ✅
   - 프로젝트 열기
   - Gradle Sync 완료 대기

3. **에뮬레이터 실행** ✅
   - Device Manager에서 에뮬레이터 선택
   - Play 버튼 클릭
   - 부팅 완료 대기

4. **앱 실행** ✅
   - Run 버튼 클릭
   - 권한 허용

5. **테스트** ✅
   - 사진 선택
   - 처리 완료 확인
   - Logcat에서 로그 확인

### 매번 테스트할 때

1. ✅ 서버 실행 확인 (`python main.py`)
2. ✅ Android Studio에서 프로젝트 열기
3. ✅ 에뮬레이터/기기 연결 확인
4. ✅ 앱 실행
5. ✅ 테스트 진행
6. ✅ Logcat 확인

---

## 📊 테스트 시나리오

### 시나리오 1: 정상 작동 테스트

**목적**: 앱이 정상적으로 작동하는지 확인

**단계**:
1. 서버 실행
2. 앱 실행
3. 갤러리에서 작은 이미지 선택 (1MB 이하)
4. 처리 완료까지 대기
5. 갤러리에서 보호된 이미지 확인

**예상 결과**:
- ✅ 모든 단계가 성공적으로 완료
- ✅ 보호된 이미지가 갤러리에 저장됨
- ✅ 원본 이미지가 삭제됨
- ✅ Logcat에 오류 없음

### 시나리오 2: 네트워크 오류 테스트

**목적**: 네트워크 오류 시 앱이 어떻게 동작하는지 확인

**단계**:
1. 서버를 실행하지 않음
2. 앱 실행
3. 이미지 선택
4. 오류 메시지 확인

**예상 결과**:
- ✅ "네트워크 연결 오류" 메시지 표시
- ✅ 앱이 크래시하지 않음
- ✅ Logcat에 오류 로그 표시

### 시나리오 3: 권한 거부 테스트

**목적**: 권한이 거부되었을 때의 동작 확인

**단계**:
1. 앱 설정에서 권한 모두 거부
2. 앱 실행
3. 이미지 선택 시도
4. 권한 요청 팝업 확인

**예상 결과**:
- ✅ 권한 요청 팝업 표시
- ✅ 권한 거부 시 적절한 메시지 표시

---

## 🎓 학습 가이드

### 처음 시작하는 분들을 위한 순서

1. **서버 실행부터** (1단계)
   - 서버가 제대로 실행되는지 확인
   - 브라우저에서 테스트 (`http://localhost:8000`)

2. **PC IP 주소 확인** (1-8단계)
   - `ipconfig` 명령어로 IP 주소 확인
   - 서버 주소 변경 (`RetrofitClient.kt`)

3. **안드로이드 폰 연결** (3단계)
   - 개발자 옵션 활성화
   - USB 디버깅 활성화
   - USB 케이블로 연결

4. **앱 실행 및 테스트** (3단계)
   - 앱 실행
   - 권한 허용
   - 이미지 선택하여 테스트

5. **Logcat 확인** (4단계)
   - 로그를 보는 방법 익히기
   - 정상 작동 시 로그 패턴 기억하기

6. **오류 발생 시** (4단계, 문제 해결 가이드)
   - 오류 로그 확인
   - 체크리스트로 원인 찾기

### 자주 하는 실수

1. **서버를 실행하지 않고 앱 실행**
   - 항상 서버를 먼저 실행하세요!

2. **서버 주소를 잘못 설정**
   - 실제 안드로이드 폰: PC IP 주소 사용 (`http://192.168.0.100:8000`)
   - IP 주소가 변경되었는지 확인 (`ipconfig`)

3. **권한을 허용하지 않음**
   - 앱이 작동하려면 권한이 필요합니다

4. **같은 Wi-Fi에 연결하지 않음**
   - 실제 기기 테스트 시 필수!

---

## 🆘 도움 요청 시 포함할 정보

문제가 해결되지 않을 때, 다음 정보를 함께 제공하세요:

1. **오류 메시지**
   - Logcat의 전체 오류 로그 복사

2. **환경 정보**
   - Android Studio 버전
   - Android 버전 (에뮬레이터/기기)
   - OS (Windows/Mac/Linux)
   - Python 버전

3. **재현 단계**
   - 어떤 단계에서 오류가 발생했는지
   - 정확히 무엇을 했는지

4. **서버 상태**
   - 서버가 실행 중인지
   - 서버 로그 내용

5. **스크린샷**
   - 오류 화면
   - Logcat 화면

---

## 💻 에뮬레이터 사용 (선택사항)

**참고**: 이 가이드는 실제 안드로이드 폰을 사용하는 것을 권장합니다. 하지만 에뮬레이터를 사용하고 싶다면 아래 방법을 따르세요.

### 에뮬레이터란?

**에뮬레이터**는 컴퓨터에서 안드로이드 폰을 시뮬레이션하는 프로그램입니다. 실제 기기 없이도 앱을 테스트할 수 있습니다.

### 에뮬레이터 생성 (처음 한 번만)

**AVD Manager 열기**:
1. 상단 메뉴: **Tools** → **Device Manager**
2. 또는 상단 툴바의 기기 아이콘 클릭

**새 에뮬레이터 만들기**:
1. **Create Device** 클릭
2. 기기 선택 (예: Pixel 5)
3. **Next** 클릭
4. 시스템 이미지 선택:
   - **API Level 34** (Android 14) 권장
   - 다운로드 필요 시 **Download** 클릭
5. **Next** → **Finish**

**에뮬레이터 사양 권장**:
- RAM: 최소 2GB (4GB 권장)
- 해상도: 1080x1920 이상

### 에뮬레이터 실행

1. **Device Manager**에서 만든 에뮬레이터 선택
2. **▶️ Play** 버튼 클릭
3. 에뮬레이터가 부팅될 때까지 대기 (1~3분)

### 에뮬레이터 사용 시 서버 주소

**중요**: 에뮬레이터를 사용할 때는 서버 주소를 다르게 설정해야 합니다!

1. `RetrofitClient.kt` 파일 열기
2. `BASE_URL`을 다음과 같이 변경:
   ```kotlin
   const val BASE_URL = "http://10.0.2.2:8000"
   ```
   (에뮬레이터는 `10.0.2.2`가 PC의 `localhost`를 의미합니다)

3. 파일 저장 및 프로젝트 빌드

### 에뮬레이터에서 앱 실행

1. Android Studio에서 에뮬레이터 선택
2. **▶️ Run** 버튼 클릭
3. 권한 허용
4. 테스트 진행

**참고**: 에뮬레이터는 실제 기기보다 느릴 수 있으며, 네트워크 연결이 다르게 작동할 수 있습니다.

---

## 📚 추가 리소스

### 공식 문서

- [Android 개발자 가이드](https://developer.android.com/guide)
- [Retrofit 문서](https://square.github.io/retrofit/)
- [FastAPI 문서](https://fastapi.tiangolo.com/)

### 유용한 도구

- **Postman**: API 테스트 도구
- **Charles Proxy**: 네트워크 트래픽 분석
- **Android Device Monitor**: 기기 상태 모니터링

---

**이 가이드를 따라하시면 PhotoGuard 앱을 성공적으로 실행하고 테스트할 수 있습니다!** 🎉

문제가 발생하면 체크리스트를 하나씩 확인해보세요. 대부분의 문제는 서버 실행, 네트워크 설정, 권한 문제입니다.

행운을 빕니다! 🚀
