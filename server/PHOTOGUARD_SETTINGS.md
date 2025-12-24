# PhotoGuard 노이즈 강도 조절 가이드

PhotoGuard의 노이즈 강도와 반복 횟수를 조절하는 방법을 설명합니다.

## 📊 현재 설정값

### 기본 설정 (수정 후)
- **노이즈 강도 (perturbation_budget)**: `0.03` (기본 보호), `0.05` (Meitu 보정)
- **반복 횟수 (num_iterations)**: `5` (기본값)

### 이전 설정
- **노이즈 강도**: `0.05` (기본 보호), `0.07` (Meitu 보정)
- **반복 횟수**: `10` (기본값)

---

## 🔧 노이즈 강도 조절 방법

### 1. 노이즈 강도 (perturbation_budget)란?

**perturbation_budget**는 이미지에 추가되는 노이즈의 최대 강도를 의미합니다.

- **범위**: 0.0 ~ 1.0
- **값이 작을수록**: 노이즈가 적어서 이미지 품질이 좋지만, 보호 효과가 약함
- **값이 클수록**: 노이즈가 많아서 보호 효과가 강하지만, 이미지 품질이 저하됨

### 2. 권장값

| 용도 | 권장값 | 설명 |
|------|--------|------|
| **기본 보호** | 0.03 ~ 0.05 | 일반적인 이미지 보호 |
| **Meitu 보정** | 0.05 ~ 0.07 | 보정 후에도 자연스러운 품질 유지 |
| **강력한 보호** | 0.08 ~ 0.10 | 최대 보호 효과 (품질 저하 가능) |
| **최소 보호** | 0.01 ~ 0.02 | 거의 보이지 않는 노이즈 (약한 보호) |

### 3. 노이즈 강도 조절 위치

#### 방법 1: 코드에서 직접 수정

**기본 보호 (`server/main.py`):**
```python
protected_image = protect_image_simple(
    image,
    perturbation_budget=0.03,  # 이 값을 변경 (0.01 ~ 0.10)
    num_iterations=5
)
```

**Meitu 보정 (`server/meitu_processor.py`):**
```python
protected_image = protect_image_simple(
    styled_image,
    perturbation_budget=protection_budget,  # API 파라미터로 전달됨
    num_iterations=5
)
```

**Meitu 보정 API 기본값 (`server/main.py`):**
```python
protection_budget: float = Query(default=0.05, description="PhotoGuard 노이즈 레벨 (0~1)")
```

#### 방법 2: API 파라미터로 전달 (Meitu 보정)

Meitu 보정 API를 호출할 때 `protection_budget` 파라미터를 전달할 수 있습니다:

```bash
POST /api/meitu-protect
{
  "file": "...",
  "style": "눈내리는밤",
  "protect": true,
  "protection_budget": 0.03  # 원하는 값으로 설정
}
```

#### 방법 3: PhotoGuard API 직접 사용

`server/photoguard_api.py`의 기본값을 변경:

```python
def encoder_attack(
    self,
    image: Image.Image,
    perturbation_budget: float = 0.03,  # 기본값 변경
    num_iterations: int = 5,  # 반복 횟수 변경
    ...
):
```

---

## 🔄 반복 횟수 조절 방법

### 1. 반복 횟수 (num_iterations)란?

**num_iterations**는 PGD (Projected Gradient Descent) 공격의 반복 횟수입니다.

- **값이 작을수록**: 처리 속도가 빠르지만, 보호 효과가 약할 수 있음
- **값이 클수록**: 보호 효과가 강하지만, 처리 시간이 오래 걸림

### 2. 권장값

| 반복 횟수 | 처리 시간 | 보호 효과 | 권장 용도 |
|----------|----------|----------|----------|
| **3** | 매우 빠름 | 약함 | 테스트용 |
| **5** | 빠름 | 보통 | **기본값 (현재 설정)** |
| **10** | 보통 | 강함 | 이전 설정 |
| **15** | 느림 | 매우 강함 | 최대 보호 필요 시 |
| **20+** | 매우 느림 | 최대 | 특수한 경우만 |

### 3. 반복 횟수 조절 위치

**PhotoGuard API (`server/photoguard_api.py`):**
```python
def encoder_attack(
    self,
    image: Image.Image,
    perturbation_budget: float = 0.03,
    num_iterations: int = 5,  # 이 값을 변경
    ...
):
```

**기본 보호 (`server/main.py`):**
```python
protected_image = protect_image_simple(
    image,
    perturbation_budget=0.03,
    num_iterations=5  # 이 값을 변경
)
```

**Meitu 보정 (`server/meitu_processor.py`):**
```python
protected_image = protect_image_simple(
    styled_image,
    perturbation_budget=protection_budget,
    num_iterations=5  # 이 값을 변경
)
```

---

## 📝 설정 변경 예시

### 예시 1: 노이즈 강도를 더 낮추기 (0.03 → 0.02)

**`server/main.py` 수정:**
```python
protected_image = protect_image_simple(
    image,
    perturbation_budget=0.02,  # 0.03에서 0.02로 변경
    num_iterations=5
)
```

**`server/main.py` (Meitu 보정 기본값):**
```python
protection_budget: float = Query(default=0.03, description="...")  # 0.05에서 0.03으로 변경
```

### 예시 2: 반복 횟수를 더 줄이기 (5 → 3)

**`server/photoguard_api.py` 수정:**
```python
def encoder_attack(
    self,
    image: Image.Image,
    perturbation_budget: float = 0.03,
    num_iterations: int = 3,  # 5에서 3으로 변경
    ...
):
```

**`server/main.py` 수정:**
```python
protected_image = protect_image_simple(
    image,
    perturbation_budget=0.03,
    num_iterations=3  # 5에서 3으로 변경
)
```

### 예시 3: 노이즈 강도를 높이기 (더 강한 보호)

**`server/main.py` 수정:**
```python
protected_image = protect_image_simple(
    image,
    perturbation_budget=0.08,  # 0.03에서 0.08로 변경 (더 강한 보호)
    num_iterations=5
)
```

---

## ⚖️ 노이즈 강도 vs 이미지 품질

### 균형점 찾기

노이즈 강도와 이미지 품질은 반비례 관계입니다:

```
노이즈 강도 ↑ → 보호 효과 ↑ → 이미지 품질 ↓
노이즈 강도 ↓ → 보호 효과 ↓ → 이미지 품질 ↑
```

### 권장 조합

| 목적 | 노이즈 강도 | 반복 횟수 | 예상 결과 |
|------|------------|----------|----------|
| **최고 품질** | 0.02 | 3 | 거의 보이지 않는 노이즈, 약한 보호 |
| **균형** | 0.03 ~ 0.05 | 5 | 적당한 보호, 좋은 품질 (현재 설정) |
| **강한 보호** | 0.07 ~ 0.10 | 10 | 강한 보호, 약간의 품질 저하 |

---

## 🔍 현재 적용된 변경사항

### ✅ 수정 완료

1. **노이즈 강도 낮춤**:
   - 기본 보호: `0.05` → `0.03`
   - Meitu 보정: `0.07` → `0.05`

2. **반복 횟수 줄임**:
   - 모든 경우: `10` → `5`

3. **함수 시그니처 업데이트**:
   - `protect_image_simple()`에 `num_iterations` 파라미터 추가
   - 모든 호출 위치에서 `num_iterations=5` 명시

---

## 🧪 테스트 방법

설정을 변경한 후 다음을 확인하세요:

1. **이미지 품질 확인**: 보호된 이미지가 자연스러운지 확인
2. **보호 효과 확인**: AI 모델로 편집 시도하여 보호가 작동하는지 확인
3. **처리 시간 확인**: 반복 횟수 변경 시 처리 시간 변화 확인

---

## 📌 참고사항

- 노이즈 강도는 **0.0 ~ 1.0** 범위 내에서 설정해야 합니다
- 반복 횟수는 **1 이상의 정수**여야 합니다
- 값이 너무 작으면 보호 효과가 없을 수 있습니다
- 값이 너무 크면 이미지 품질이 크게 저하될 수 있습니다
- Meitu 보정 후에는 노이즈가 덜 보이도록 낮은 값을 권장합니다

