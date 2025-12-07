# PhotoGuard 서버

FastAPI 기반 이미지 보호 처리 서버입니다.

## 📋 요구사항

### 필수 요구사항

- **Python 3.8 이상** (3.10+ 권장)
- **pip** (Python 패키지 관리자)

### 시스템 요구사항

- **메모리**: 최소 4GB RAM (실제 PhotoGuard API 사용 시 8GB+ 권장)
- **디스크**: 최소 2GB 여유 공간
- **GPU** (선택사항): CUDA 지원 GPU (실제 PhotoGuard API 사용 시 권장)

### Python 버전 확인

```bash
python --version
# 또는
python3 --version
```

**Python 3.8 미만인 경우**: [Python 다운로드](https://www.python.org/downloads/)

## 🚀 빠른 시작

### 1. Python 설치 확인

```bash
python --version
# Python 3.8 이상 필요
```

### 2. 환경 확인 (선택사항)

Python 버전과 필수 모듈을 확인:
```bash
python python-version-check.py
```

### 3. 라이브러리 설치

**기본 설치** (간단한 예시 버전):
```bash
pip install -r requirements.txt
```

**전체 설치** (실제 PhotoGuard API 사용 시):
```bash
pip install -r requirements-full.txt
```

**주의**: `requirements-full.txt`는 PyTorch 등 큰 라이브러리를 포함하므로 설치에 시간이 걸립니다 (10-30분).

### 4. 서버 실행

```bash
python main.py
```

서버가 `http://localhost:8000`에서 실행됩니다.

## 🔧 설치 옵션

### 옵션 1: 기본 설치 (간단한 예시)

현재 코드는 간단한 노이즈 추가 예시로 작동합니다.

```bash
pip install -r requirements.txt
```

**포함된 라이브러리**:
- FastAPI, Uvicorn
- Pillow, NumPy
- 기본 이미지 처리만 가능

### 옵션 2: 전체 설치 (실제 PhotoGuard API)

실제 PhotoGuard API를 사용하려면:

```bash
pip install -r requirements-full.txt
```

**포함된 라이브러리**:
- FastAPI, Uvicorn
- PyTorch, Torchvision
- Transformers, Diffusers
- Stable Diffusion 관련 라이브러리

**주의사항**:
- GPU 사용 시 CUDA 버전에 맞는 PyTorch 설치 필요
- CPU만 사용: `pip install torch torchvision --index-url https://download.pytorch.org/whl/cpu`
- 설치 시간: 10-30분 (인터넷 속도에 따라 다름)

## 📝 실제 PhotoGuard API 통합

현재 `main.py`의 `apply_photoguard_protection()` 함수는 간단한 예시입니다.

실제 PhotoGuard API를 사용하려면:

1. `requirements-full.txt` 설치
2. `main.py`의 `apply_photoguard_protection()` 함수를 실제 PhotoGuard API로 교체
3. PhotoGuard 모델 로드 및 초기화 코드 추가

**예시 구조**:
```python
def apply_photoguard_protection(image: Image.Image) -> Image.Image:
    # 실제 PhotoGuard API 호출
    # 예: photoguard_model.process(image)
    pass
```

## 🌐 API 엔드포인트

### POST /api/photoguard/process

이미지 보호 처리 요청

**요청**:
- `file`: 이미지 파일 (Multipart Form Data)
- `request_type`: "immunize" (쿼리 파라미터)

**응답**:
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

### GET /static/{filename}

처리된 이미지 다운로드

### GET /docs

API 문서 (Swagger UI)

### GET /health

서버 상태 확인

## 📁 디렉토리 구조

```
server/
├── main.py                  # 서버 메인 파일
├── requirements.txt         # 기본 의존성
├── requirements-full.txt    # 전체 의존성 (PhotoGuard API용)
├── README.md                # 이 파일
├── uploads/                 # 업로드된 원본 이미지 (자동 생성)
├── results/                 # 처리 결과 (자동 생성)
└── static/                  # 처리된 이미지 (자동 생성)
```

## 🐛 문제 해결

### 포트 8000이 이미 사용 중

다른 포트로 실행:
```python
# main.py 수정
uvicorn.run("main:app", host="0.0.0.0", port=8001)
```

### 라이브러리 설치 오류

```bash
# pip 업그레이드
pip install --upgrade pip

# 개별 설치
pip install fastapi uvicorn python-multipart Pillow numpy
```

### PyTorch 설치 오류 (requirements-full.txt 사용 시)

**CPU만 사용**:
```bash
pip install torch torchvision --index-url https://download.pytorch.org/whl/cpu
```

**GPU 사용**:
- CUDA 버전 확인: `nvidia-smi`
- [PyTorch 공식 사이트](https://pytorch.org/get-started/locally/)에서 맞는 버전 설치

### 메모리 부족

- 이미지 크기 제한 추가
- 배치 처리 크기 조정
- GPU 메모리 관리

## 📚 참고 자료

- [FastAPI 문서](https://fastapi.tiangolo.com/)
- [PyTorch 문서](https://pytorch.org/docs/)
- [PhotoGuard GitHub](https://github.com/) (실제 리포지토리 확인 필요)

## ⚠️ 주의사항

1. **Python 버전**: Python 3.8 이상 필수 (3.10+ 권장)
2. **메모리**: 실제 PhotoGuard API 사용 시 충분한 메모리 필요
3. **GPU**: GPU 사용 시 CUDA 설치 필요
4. **라이선스**: PhotoGuard API의 라이선스 확인 필요

---

**문제가 있으면 이슈를 등록하거나 문서를 참고하세요!** 🚀
