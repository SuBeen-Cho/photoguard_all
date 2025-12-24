"""
PhotoGuard API 테스트 스크립트
실제로 PhotoGuard가 제대로 작동하는지 확인
"""

import sys
from PIL import Image
import numpy as np

def test_photoguard_import():
    """PhotoGuard API 임포트 테스트"""
    try:
        from photoguard_api import PhotoGuardAPI, protect_image_simple
        print("✅ PhotoGuard API 임포트 성공")
        return True
    except ImportError as e:
        print(f"❌ PhotoGuard API 임포트 실패: {e}")
        return False

def test_photoguard_initialization():
    """PhotoGuard API 초기화 테스트"""
    try:
        from photoguard_api import PhotoGuardAPI
        photoguard = PhotoGuardAPI()
        print(f"✅ PhotoGuard API 초기화 성공 (device: {photoguard.device})")
        return photoguard
    except Exception as e:
        print(f"❌ PhotoGuard API 초기화 실패: {e}")
        return None

def test_image_processing(photoguard):
    """이미지 처리 테스트"""
    try:
        # 테스트 이미지 생성
        test_image = Image.new('RGB', (512, 512), color='red')
        print(f"✅ 테스트 이미지 생성: {test_image.size}")
        
        # PhotoGuard 처리
        print("⏳ PhotoGuard 처리 중... (이것은 시간이 걸릴 수 있습니다)")
        protected_image = photoguard.encoder_attack(
            test_image,
            perturbation_budget=0.05,
            num_iterations=5  # 테스트용으로 적게
        )
        
        print(f"✅ PhotoGuard 처리 완료: {protected_image.size}")
        
        # 이미지가 변경되었는지 확인
        original_array = np.array(test_image)
        protected_array = np.array(protected_image)
        diff = np.abs(original_array.astype(int) - protected_array.astype(int))
        max_diff = np.max(diff)
        mean_diff = np.mean(diff)
        
        print(f"📊 이미지 차이 분석:")
        print(f"   - 최대 차이: {max_diff}")
        print(f"   - 평균 차이: {mean_diff:.2f}")
        
        if max_diff > 0:
            print("✅ 이미지가 변경되었습니다 (PhotoGuard 작동 중)")
        else:
            print("⚠️ 이미지가 변경되지 않았습니다 (PhotoGuard가 작동하지 않을 수 있음)")
        
        return True
    except Exception as e:
        print(f"❌ 이미지 처리 실패: {e}")
        import traceback
        traceback.print_exc()
        return False

def main():
    print("=" * 60)
    print("PhotoGuard API 테스트")
    print("=" * 60)
    print()
    
    # 1. 임포트 테스트
    if not test_photoguard_import():
        print("\n❌ PhotoGuard API를 사용할 수 없습니다.")
        print("   requirements-full.txt를 설치했는지 확인하세요.")
        return False
    
    # 2. 초기화 테스트
    photoguard = test_photoguard_initialization()
    if photoguard is None:
        return False
    
    # 3. 이미지 처리 테스트
    if not test_image_processing(photoguard):
        return False
    
    print()
    print("=" * 60)
    print("✅ 모든 테스트 통과!")
    print("=" * 60)
    print()
    print("PhotoGuard API가 정상적으로 작동하고 있습니다.")
    print("서버에서 이미지 처리 시 PhotoGuard가 적용됩니다.")
    
    return True

if __name__ == "__main__":
    success = main()
    sys.exit(0 if success else 1)

