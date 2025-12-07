# ⚡ PhotoGuard 빠른 시작 가이드

가장 빠르게 앱을 실행하는 방법입니다. 5분 안에 시작할 수 있습니다!

## 🚀 빠른 시작 (실제 안드로이드 폰 사용)

이 가이드는 실제 안드로이드 폰을 사용하여 테스트하는 방법입니다.

### 1단계: 서버 실행 (2분)

**명령 프롬프트(터미널) 열기**:
- Windows: `Win + R` → `cmd` 입력 → Enter
- Mac: `Cmd + Space` → `터미널` 입력 → Enter

**서버 폴더로 이동**:
```bash
cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
```

**라이브러리 설치** (처음 한 번만):
```bash
pip install -r requirements.txt
```

**서버 실행**:
```bash
python main.py
```

**확인**: 브라우저에서 `http://localhost:8000` 접속 → JSON 응답이 보이면 성공!

**중요**: 서버 창을 닫지 마세요! 계속 실행되어야 합니다.

**참고**: 현재 서버는 간단한 노이즈 추가 방식으로 이미지를 처리합니다. 기본 동작 테스트에는 문제가 없으며, 앱의 전체 흐름이 정상 작동합니다.

---

### 2단계: PC IP 주소 확인 (30초)

**Windows에서**:
```bash
ipconfig
```
- "IPv4 주소" 찾기 (예: `192.168.0.100`)

**Mac/Linux에서**:
```bash
ifconfig
```

**중요**: 이 IP 주소를 기억해두세요!

---

### 3단계: 서버 주소 변경 (1분)

1. **Android Studio 열기**
2. **프로젝트 열기**: `PhotoguardApp` 폴더 선택
3. **파일 열기**: `app/src/main/java/com/example/photoguardapp/RetrofitClient.kt`
4. **서버 주소 변경**:
   ```kotlin
   const val BASE_URL = "http://192.168.0.100:8000"  // 위에서 확인한 IP 주소로 변경
   ```
5. **파일 저장** (`Ctrl + S`)
6. **프로젝트 빌드** (`Ctrl + F9`)

---

### 4단계: 안드로이드 폰 연결 (2분)

1. **개발자 옵션 활성화**
   - 설정 → 휴대전화 정보 → 빌드 번호 7번 탭
2. **USB 디버깅 활성화**
   - 설정 → 개발자 옵션 → USB 디버깅 켜기
3. **USB 케이블로 PC와 연결**
4. **"USB 디버깅 허용" 팝업 → 허용 클릭**

**확인**: Android Studio 상단 툴바에 폰 모델명이 표시되면 성공!

---

### 5단계: 앱 실행 (1분)

1. **Gradle Sync 완료 대기** (처음에는 5~10분 걸릴 수 있음)
2. **상단 툴바에서 연결된 폰 선택 확인**
3. **▶️ Run 버튼 클릭** (또는 `Shift + F10`)
4. **권한 허용**: "사진 및 미디어 파일" → 허용, "카메라" → 허용

**완료!** 앱이 실행됩니다.

**중요**: PC와 폰이 같은 Wi-Fi에 연결되어 있어야 합니다!

---

## ✅ 테스트

1. 앱에서 "📷 사진 촬영/선택" 버튼 클릭
2. 갤러리에서 이미지 선택
3. 처리 완료 대기 (5초~1분)
4. 갤러리에서 "PhotoGuard_보호됨_..." 파일 확인

---

## 🆘 문제 발생 시

### 서버가 실행되지 않음

**오류**: `ModuleNotFoundError: No module named 'fastapi'`

**해결**:
```bash
cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
pip install --upgrade pip
pip install -r requirements.txt
python main.py
```

### Python 버전 오류

**오류**: Python 3.7 이하

**해결**: [Python 다운로드](https://www.python.org/downloads/) → Python 3.10 이상 설치

### 앱이 서버에 연결되지 않음

**확인 사항** (순서대로 확인):
1. ✅ 서버가 실행 중인가요? (`http://localhost:8000` 접속 확인)
2. ✅ PC와 폰이 같은 Wi-Fi에 연결되어 있나요?
3. ✅ `BASE_URL`이 PC IP 주소로 변경되었나요? (`RetrofitClient.kt` 확인)
4. ✅ PC IP 주소가 올바른가요? (`ipconfig`로 다시 확인)
5. ✅ 방화벽이 포트 8000을 막고 있지 않나요? (Windows 방화벽 설정 확인)

### 더 자세한 가이드

- **GUIDE.md** - 완전한 가이드 (모든 단계와 문제 해결법 포함)
- **README.md** - 프로젝트 개요

---

## 📝 빠른 참조

**서버 실행 명령어**:
```bash
cd C:\Users\조수빈\AndroidStudioProjects\PhotoguardApp\server
python main.py
```

**서버 확인**:
- 브라우저: `http://localhost:8000`
- API 문서: `http://localhost:8000/docs`

**서버 중지**:
- 명령 프롬프트 창에서 `Ctrl + C`

---

**이제 앱을 사용할 수 있습니다!** 🎉

문제가 있으면 **GUIDE.md**를 참고하세요. 모든 해결 방법이 상세히 설명되어 있습니다.

