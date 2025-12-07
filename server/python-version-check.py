#!/usr/bin/env python
"""
Python 버전 호환성 확인 스크립트
PhotoGuard 서버 실행 전 Python 버전을 확인합니다.
"""

import sys

def check_python_version():
    """Python 버전이 요구사항을 만족하는지 확인"""
    version = sys.version_info
    major = version.major
    minor = version.minor
    
    print(f"현재 Python 버전: {major}.{minor}.{version.micro}")
    print(f"Python 실행 경로: {sys.executable}")
    
    # 최소 요구사항: Python 3.8
    if major < 3 or (major == 3 and minor < 8):
        print("❌ 오류: Python 3.8 이상이 필요합니다!")
        print(f"   현재 버전: {major}.{minor}.{version.micro}")
        print("   업그레이드: https://www.python.org/downloads/")
        return False
    
    # 권장 버전: Python 3.10+
    if major == 3 and minor >= 10:
        print("✅ Python 버전이 요구사항을 만족합니다 (권장 버전)")
        return True
    elif major == 3 and minor >= 8:
        print("✅ Python 버전이 요구사항을 만족합니다 (최소 버전)")
        print("⚠️  권장: Python 3.10 이상으로 업그레이드하세요")
        return True
    
    return False

def check_required_modules():
    """필수 모듈이 설치되어 있는지 확인"""
    required_modules = [
        'fastapi',
        'uvicorn',
        'PIL',  # Pillow
        'numpy'
    ]
    
    missing_modules = []
    
    for module in required_modules:
        try:
            if module == 'PIL':
                __import__('PIL')
            else:
                __import__(module)
            print(f"✅ {module}: 설치됨")
        except ImportError:
            print(f"❌ {module}: 설치되지 않음")
            missing_modules.append(module)
    
    if missing_modules:
        print("\n⚠️  누락된 모듈을 설치하세요:")
        print("   pip install -r requirements.txt")
        return False
    
    print("\n✅ 모든 필수 모듈이 설치되어 있습니다!")
    return True

if __name__ == "__main__":
    print("=" * 50)
    print("PhotoGuard 서버 - 환경 확인")
    print("=" * 50)
    print()
    
    # Python 버전 확인
    version_ok = check_python_version()
    print()
    
    if not version_ok:
        sys.exit(1)
    
    # 모듈 확인
    modules_ok = check_required_modules()
    print()
    
    if version_ok and modules_ok:
        print("=" * 50)
        print("✅ 환경 확인 완료! 서버를 실행할 수 있습니다.")
        print("=" * 50)
        print("\n서버 실행: python main.py")
    else:
        print("=" * 50)
        print("❌ 환경 확인 실패. 위의 오류를 해결하세요.")
        print("=" * 50)
        sys.exit(1)

