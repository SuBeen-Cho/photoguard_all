# MediaPipe 설치 및 문제 해결 가이드

## 🔍 MediaPipe 사용 불가 원인 분석

MediaPipe가 사용할 수 없다는 경고가 나타나는 주요 원인들:

### 1. **MediaPipe가 설치되지 않음** (가장 흔한 원인)

**확인 방법:**
```bash
pip list | findstr mediapipe
# 또는
python -c "import mediapipe; print(mediapipe.__version__)"
```

**해결 방법:**
```bash
pip install mediapipe
```

### 2. **Python 버전 호환성 문제**

MediaPipe는 Python 3.8-3.11을 지원합니다.

**확인 방법:**
```bash
python --version
```

**해결 방법:**
- Python 3.8 이상, 3.11 이하 버전 사용
- Python 3.12 이상인 경우: Python 3.11로 다운그레이드 또는 가상환경 사용

### 3. **Windows에서의 특수 문제**

Windows에서 MediaPipe 설치 시 자주 발생하는 문제:

#### 문제 A: Visual C++ Redistributable 누락
**증상:** `ImportError: DLL load failed`

**해결 방법:**
1. [Microsoft Visual C++ Redistributable](https://aka.ms/vs/17/release/vc_redist.x64.exe) 다운로드 및 설치
2. 재부팅 후 다시 시도

#### 문제 B: Protobuf 버전 충돌
**증상:** `TypeError: Descriptors cannot not be created directly`

**해결 방법:**
```bash
pip uninstall protobuf
pip install protobuf==3.20.3
pip install mediapipe
```

### 4. **가상환경 문제**

**확인 방법:**
```bash
# 현재 활성화된 가상환경 확인
where python
```

**해결 방법:**
```bash
# 가상환경 생성 및 활성화
python -m venv venv
venv\Scripts\activate  # Windows
# 또는
source venv/bin/activate  # Linux/Mac

# 가상환경에서 MediaPipe 설치
pip install mediapipe
```

### 5. **의존성 충돌**

다른 패키지와의 의존성 충돌 가능성

**해결 방법:**
```bash
# 모든 패키지 재설치
pip uninstall mediapipe
pip install --upgrade pip
pip install mediapipe
```

### 6. **설치는 되었지만 Import 오류**

**확인 방법:**
```bash
python -c "import mediapipe as mp; print('OK')"
```

**해결 방법:**
- Python 경로 확인
- 다른 Python 인터프리터 사용 중인지 확인

## 🛠️ 단계별 해결 방법

### 방법 1: 기본 설치 (권장)

```bash
# 1. pip 업그레이드
python -m pip install --upgrade pip

# 2. MediaPipe 설치
pip install mediapipe

# 3. 설치 확인
python -c "import mediapipe; print('MediaPipe 설치 성공:', mediapipe.__version__)"
```

### 방법 2: 특정 버전 설치

```bash
pip install mediapipe==0.10.8
```

### 방법 3: 의존성과 함께 설치

```bash
pip install mediapipe[full]
```

### 방법 4: Windows 전용 해결책

```bash
# 1. Visual C++ Redistributable 설치 확인
# 2. Protobuf 버전 조정
pip uninstall protobuf
pip install protobuf==3.20.3

# 3. MediaPipe 설치
pip install mediapipe

# 4. 설치 확인
python -c "import mediapipe; print('OK')"
```

## 🔬 상세 진단

서버를 실행하면 더 자세한 오류 정보가 표시됩니다:

```
WARNING - MediaPipe를 사용할 수 없습니다. 얼굴 감지가 제한될 수 있습니다.
WARNING - ImportError 상세: [오류 메시지]
WARNING - MediaPipe 설치 방법: pip install mediapipe
```

이 메시지를 확인하여 정확한 원인을 파악할 수 있습니다.

## ✅ 설치 확인

서버 실행 후 다음 메시지가 나타나면 성공:

```
INFO - MediaPipe 사용 가능
```

## 📝 추가 참고사항

### MediaPipe 대안 (임시)

MediaPipe가 설치되지 않는 경우, 얼굴 감지 기능은 비활성화되지만:
- 전체 배경에 스타일이 적용됩니다
- 얼굴 보호 없이 보정이 진행됩니다

### MediaPipe 없이 테스트

MediaPipe 없이도 서버는 실행되지만:
- 얼굴 감지 기능이 작동하지 않습니다
- `/api/detect-faces` 엔드포인트는 빈 결과를 반환합니다
- Meitu 보정은 전체 배경에 적용됩니다

## 🆘 여전히 문제가 있다면

1. **Python 버전 확인**: `python --version`
2. **pip 버전 확인**: `pip --version`
3. **설치 로그 확인**: `pip install mediapipe -v` (상세 로그)
4. **오류 메시지 전체 확인**: 서버 실행 시 나타나는 모든 오류 메시지 복사

