"""
HuggingFace 로그인 스크립트
Windows에서 huggingface-cli 명령어가 작동하지 않을 때 사용
"""

from huggingface_hub import login
import getpass

def main():
    print("=" * 60)
    print("HuggingFace 로그인")
    print("=" * 60)
    print()
    print("1. https://huggingface.co/settings/tokens 방문")
    print("2. 'New token' 버튼 클릭")
    print("3. 토큰 생성 후 복사")
    print()
    
    token = input("토큰을 입력하세요: ").strip()
    
    if not token:
        print("❌ 토큰이 입력되지 않았습니다.")
        return
    
    try:
        login(token=token)
        print()
        print("✅ 로그인 성공!")
        print(f"토큰이 저장되었습니다: ~/.huggingface/token")
    except Exception as e:
        print()
        print(f"❌ 로그인 실패: {str(e)}")
        print("토큰을 확인하고 다시 시도하세요.")

if __name__ == "__main__":
    main()

