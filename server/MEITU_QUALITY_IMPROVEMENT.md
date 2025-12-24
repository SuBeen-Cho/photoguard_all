# Meitu 보정 품질 개선 가이드

## 🔍 문제점 분석

### 발생했던 문제
- 이미지와 얼굴이 너무 많이 뭉개짐
- 기괴하고 부자연스러운 결과
- 원본 이미지의 특징이 과도하게 변경됨

### 원인
1. **strength=0.7이 너무 높음**: 원본 이미지가 너무 많이 변경됨
2. **패딩 50%가 너무 큼**: 얼굴 영역이 너무 크게 감지되어 배경까지 변경됨
3. **512x512 고정 리사이즈**: 원본 비율을 유지하지 않아 왜곡 발생
4. **Negative prompt 부족**: 기괴한 결과를 방지하는 프롬프트가 약함
5. **추론 스텝 부족**: 30스텝으로는 품질이 부족할 수 있음

---

## ✅ 적용된 개선 사항

### 1. Inpainting 파라미터 최적화

**변경 전:**
```python
strength: float = 0.7
guidance_scale: float = 7.5
num_inference_steps: int = 30
```

**변경 후:**
```python
strength: float = 0.4  # 원본 보존 강화
guidance_scale: float = 6.5  # 자연스러운 결과
num_inference_steps: int = 40  # 품질 향상
```

**효과:**
- `strength` 감소: 원본 이미지의 특징을 더 잘 보존
- `guidance_scale` 감소: 프롬프트에 과도하게 반응하지 않음
- `num_inference_steps` 증가: 더 세밀하고 자연스러운 결과

### 2. 얼굴 마스크 패딩 감소

**변경 전:**
```python
padding = int(min(w, h) * 0.5)  # 50% 패딩
```

**변경 후:**
```python
padding = int(min(w, h) * 0.25)  # 25% 패딩
```

**효과:**
- 얼굴 영역만 정확히 보호
- 배경이 과도하게 변경되지 않음
- 더 자연스러운 경계

### 3. 이미지 리사이즈 비율 유지

**변경 전:**
```python
target_size = (512, 512)  # 고정 크기
image_resized = image.resize(target_size, Image.LANCZOS)
```

**변경 후:**
```python
max_size = 512
# 비율을 유지하면서 최대 크기로 스케일링
if max(original_size) > max_size:
    ratio = max_size / max(original_size)
    target_size = (int(original_size[0] * ratio), int(original_size[1] * ratio))
else:
    target_size = original_size
```

**효과:**
- 원본 이미지의 비율 유지
- 왜곡 방지
- 더 자연스러운 결과

### 4. Negative Prompt 강화

**변경 전:**
```python
negative_prompt = "blurry, low quality, distorted, ugly, bad anatomy, deformed"
```

**변경 후:**
```python
negative_prompt = (
    "blurry, low quality, distorted, ugly, bad anatomy, deformed, "
    "disfigured, mutated, extra limbs, missing limbs, malformed, "
    "weird face, strange face, uncanny valley, horror, nightmare, "
    "artifacts, jpeg artifacts, compression artifacts, pixelated, "
    "oversaturated, oversharpened, unnatural colors, cartoonish"
)
```

**효과:**
- 기괴한 얼굴 생성 방지
- 부자연스러운 결과 감소
- 더 현실적인 이미지 생성

---

## 📊 파라미터 조정 가이드

### Strength (편집 강도)
- **0.3-0.4**: 원본을 많이 보존 (권장)
- **0.5-0.6**: 중간 강도
- **0.7-0.8**: 강한 편집 (비추천)

### Guidance Scale (프롬프트 추종도)
- **5.0-6.0**: 자연스러운 결과 (권장)
- **6.5-7.5**: 중간 강도
- **8.0+**: 프롬프트에 과도하게 반응 (비추천)

### Num Inference Steps (추론 스텝)
- **30-40**: 기본 품질 (권장)
- **50-60**: 고품질 (시간 소요 증가)
- **20 이하**: 품질 저하 (비추천)

### 패딩 (얼굴 영역 확장)
- **20-25%**: 얼굴만 정확히 보호 (권장)
- **30-40%**: 얼굴 주변 약간 포함
- **50%+**: 과도한 영역 포함 (비추천)

---

## 🎯 추가 최적화 팁

### 1. 스타일별 파라미터 조정
특정 스타일이 너무 강하게 적용되면:
```python
# 예: "필름노와르" 스타일은 strength를 더 낮춤
if style == "필름노와르":
    strength = 0.35
```

### 2. 이미지 크기별 조정
큰 이미지의 경우:
```python
# 원본 크기 유지 (리사이즈 안 함)
if max(original_size) <= 768:
    target_size = original_size
```

### 3. 얼굴 크기별 패딩 조정
작은 얼굴의 경우:
```python
# 얼굴 크기에 따라 패딩 조정
face_size = min(w, h)
if face_size < 100:
    padding = int(face_size * 0.3)  # 작은 얼굴은 패딩 증가
else:
    padding = int(face_size * 0.25)  # 큰 얼굴은 패딩 감소
```

---

## 📝 요약

**주요 변경사항:**
1. ✅ `strength`: 0.7 → 0.4 (원본 보존 강화)
2. ✅ `guidance_scale`: 7.5 → 6.5 (자연스러운 결과)
3. ✅ `num_inference_steps`: 30 → 40 (품질 향상)
4. ✅ 패딩: 50% → 25% (얼굴 영역만 정확히 보호)
5. ✅ 이미지 리사이즈: 비율 유지 (왜곡 방지)
6. ✅ Negative prompt 강화 (기괴한 결과 방지)

**예상 효과:**
- ✅ 원본 이미지의 특징을 더 잘 보존
- ✅ 얼굴이 자연스럽게 유지됨
- ✅ 배경이 과도하게 변경되지 않음
- ✅ 기괴한 결과 감소
- ✅ 전반적인 품질 향상

---

## 🔧 추가 조정이 필요한 경우

만약 여전히 문제가 있다면:

1. **너무 약한 보정**: `strength`를 0.45-0.5로 증가
2. **너무 강한 보정**: `strength`를 0.35로 감소
3. **얼굴이 너무 많이 변경됨**: 패딩을 20%로 더 감소
4. **배경이 너무 많이 변경됨**: 패딩을 30%로 증가

각 파라미터를 점진적으로 조정하여 최적의 결과를 찾으세요!

