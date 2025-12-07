# 📸 PhotoGuard - 이미지 변조 방지 앱

AI 기반 이미지 보호 안드로이드 앱입니다. 사진을 촬영하거나 선택하면 자동으로 AI 서버에 전송하여 보호 노이즈를 삽입합니다.

## 📁 프로젝트 구조

```
PhotoguardApp/
├── app/                          # 안드로이드 앱
│   └── src/main/java/.../       # 앱 소스 코드
├── server/                       # FastAPI 서버
│   ├── main.py                  # 서버 메인 파일
│   ├── requirements.txt         # 서버 라이브러리
│   └── README.md                # 서버 가이드
├── QUICK_START.md               # ⚡ 빠른 시작 가이드
└── GUIDE.md                     # 📖 완전한 가이드
```

## 🚀 빠른 시작

### 1. 서버 실행

```bash
cd server
pip install -r requirements.txt
python main.py
```

### 2. Android Studio에서 앱 실행

1. Android Studio에서 프로젝트 열기
2. 에뮬레이터 실행 또는 실제 기기 연결
3. Run 버튼 클릭

**자세한 가이드**: `QUICK_START.md` 참고

## 📚 문서

- **QUICK_START.md** - ⚡ 5분 안에 빠르게 시작하기
- **GUIDE.md** - 📖 완전한 가이드 (모든 단계와 문제 해결법 포함)

## 🛠️ 기술 스택

### 안드로이드 앱
- Kotlin
- Retrofit (네트워크 통신)
- Glide (이미지 로딩)
- Coroutines (비동기 처리)

### 서버
- FastAPI
- Python 3.8+
- Pillow (이미지 처리)
- NumPy (수치 계산)

## 📋 요구사항

- Python 3.8 이상
- Android Studio
- Android SDK (API 24+)

## 🎯 주요 기능

1. ✅ 사진 촬영/선택
2. ✅ 자동 서버 전송
3. ✅ AI 이미지 보호 처리
4. ✅ 보호된 이미지 다운로드
5. ✅ 갤러리에 저장
6. ✅ 원본 이미지 자동 삭제

## 📝 라이선스

이 프로젝트는 교육 목적으로 제작되었습니다.

---

**문제가 있으면 가이드 문서를 참고하세요!** 📖

