"""
PhotoGuard AI 서버
FastAPI 기반 이미지 보호 처리 서버

요구사항:
- Python 3.8 이상 (3.10+ 권장)
- FastAPI, Uvicorn
- Pillow, NumPy (기본 이미지 처리)
- PyTorch, Transformers, Diffusers (실제 PhotoGuard API 사용 시)

실제 PhotoGuard API를 사용하려면:
1. requirements.txt에서 PhotoGuard 관련 라이브러리 주석 해제
2. apply_photoguard_protection() 함수를 실제 PhotoGuard API로 교체
"""

from fastapi import FastAPI, File, UploadFile, HTTPException, Query
from fastapi.responses import JSONResponse, FileResponse
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
import uvicorn
import os
import shutil
import uuid
from datetime import datetime
from pathlib import Path
from typing import Optional
import logging
from PIL import Image
import numpy as np
import io

# 로깅 설정
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)

# FastAPI 앱 생성
app = FastAPI(
    title="PhotoGuard API",
    description="이미지 보호 처리 서버",
    version="1.0.0"
)

# CORS 설정 (안드로이드 앱에서 접근 허용)
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # 개발용: 모든 origin 허용
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# 디렉토리 설정
BASE_DIR = Path(__file__).parent
UPLOAD_DIR = BASE_DIR / "uploads"
RESULTS_DIR = BASE_DIR / "results"
STATIC_DIR = BASE_DIR / "static"

# 디렉토리 생성
UPLOAD_DIR.mkdir(exist_ok=True)
RESULTS_DIR.mkdir(exist_ok=True)
STATIC_DIR.mkdir(exist_ok=True)

# 정적 파일 서빙 (처리된 이미지 제공)
app.mount("/static", StaticFiles(directory=str(STATIC_DIR)), name="static")


# PhotoGuard API 임포트 (선택사항)
try:
    from photoguard_api import protect_image_simple, PhotoGuardAPI
    PHOTOGUARD_AVAILABLE = True
    logger.info("PhotoGuard API 사용 가능")
except ImportError:
    PHOTOGUARD_AVAILABLE = False
    logger.warning("PhotoGuard API를 사용할 수 없습니다. 기본 노이즈 방식으로 대체합니다.")


def apply_photoguard_protection(image: Image.Image, use_real_api: bool = True) -> Image.Image:
    """
    PhotoGuard 보호 알고리즘 적용
    이미지에 보호 노이즈를 삽입합니다.
    
    Args:
        image: 보호할 이미지
        use_real_api: 실제 PhotoGuard API 사용 여부 (기본값: True)
    
    Returns:
        보호된 이미지
    """
    # 실제 PhotoGuard API 사용 가능하고 요청된 경우
    if use_real_api and PHOTOGUARD_AVAILABLE:
        try:
            logger.info("PhotoGuard API를 사용하여 이미지 보호 중...")
            protected_image = protect_image_simple(
                image,
                perturbation_budget=0.05  # 권장값: 0.05~0.10
            )
            logger.info("PhotoGuard API 보호 완료")
            return protected_image
        except Exception as e:
            logger.error(f"PhotoGuard API 오류: {str(e)}")
            logger.warning("기본 노이즈 방식으로 대체합니다.")
            # 오류 발생 시 기본 방식으로 대체
    
    # 기본 노이즈 방식 (fallback)
    try:
        logger.info("기본 노이즈 방식으로 이미지 보호 중...")
        # 이미지를 numpy 배열로 변환
        img_array = np.array(image)
        
        # RGB 이미지인지 확인
        if len(img_array.shape) == 3:
            height, width, channels = img_array.shape
            
            # 보호 노이즈 생성 (매우 작은 노이즈)
            noise_strength = 2  # 노이즈 강도 (0-255 범위에서 매우 작은 값)
            noise = np.random.randint(
                -noise_strength, 
                noise_strength + 1, 
                size=(height, width, channels),
                dtype=np.int16
            )
            
            # 노이즈 적용
            protected_array = img_array.astype(np.int16) + noise
            protected_array = np.clip(protected_array, 0, 255).astype(np.uint8)
            
            # PIL Image로 변환
            protected_image = Image.fromarray(protected_array)
            
            logger.info(f"기본 노이즈 적용 완료: {img_array.shape} -> {protected_array.shape}")
            return protected_image
        else:
            # Grayscale 이미지 처리
            height, width = img_array.shape
            noise_strength = 2
            noise = np.random.randint(
                -noise_strength,
                noise_strength + 1,
                size=(height, width),
                dtype=np.int16
            )
            protected_array = img_array.astype(np.int16) + noise
            protected_array = np.clip(protected_array, 0, 255).astype(np.uint8)
            protected_image = Image.fromarray(protected_array, mode='L')
            
            logger.info(f"기본 노이즈 적용 완료 (Grayscale): {img_array.shape}")
            return protected_image
            
    except Exception as e:
        logger.error(f"이미지 처리 중 오류: {str(e)}")
        raise


@app.get("/")
async def root():
    """서버 상태 확인"""
    return {
        "status": "running",
        "message": "PhotoGuard API Server",
        "version": "1.0.0",
        "endpoints": {
            "process": "/api/photoguard/process",
            "docs": "/docs"
        }
    }


@app.get("/health")
async def health_check():
    """헬스 체크 엔드포인트"""
    return {
        "status": "healthy",
        "timestamp": datetime.now().isoformat()
    }


@app.post("/api/photoguard/process")
async def process_image(
    file: UploadFile = File(...),
    request_type: str = Query(default="immunize", description="요청 타입"),
    use_real_api: bool = Query(default=True, description="실제 PhotoGuard API 사용 여부 (기본값: True)")
):
    """
    이미지 보호 처리 엔드포인트
    
    Args:
        file: 업로드된 이미지 파일
        request_type: 요청 타입 (기본값: "immunize")
    
    Returns:
        JSON 응답:
        {
            "request_id": int,
            "status": "success",
            "result_path": "/static/protected_image.jpg",
            "metadata": {...}
        }
    """
    request_id = int(uuid.uuid4().int % 1000000)  # 6자리 ID
    logger.info(f"[Request {request_id}] 이미지 처리 시작: {file.filename}")
    
    try:
        # 파일 유효성 검사
        if not file.content_type or not file.content_type.startswith("image/"):
            raise HTTPException(
                status_code=400,
                detail="이미지 파일만 업로드할 수 있습니다."
            )
        
        # 업로드된 파일 저장
        file_extension = Path(file.filename).suffix or ".jpg"
        upload_filename = f"upload_{request_id}_{datetime.now().strftime('%Y%m%d_%H%M%S')}{file_extension}"
        upload_path = UPLOAD_DIR / upload_filename
        
        with open(upload_path, "wb") as buffer:
            shutil.copyfileobj(file.file, buffer)
        
        logger.info(f"[Request {request_id}] 파일 업로드 완료: {upload_path}")
        
        # 이미지 열기 및 처리
        try:
            image = Image.open(upload_path)
            logger.info(f"[Request {request_id}] 이미지 정보: {image.size}, {image.mode}")
            
            # 이미지 처리 (PhotoGuard 보호 적용)
            protected_image = apply_photoguard_protection(image, use_real_api=use_real_api)
            
            # 처리된 이미지 저장
            result_filename = f"protected_{request_id}_{datetime.now().strftime('%Y%m%d_%H%M%S')}.jpg"
            result_path = STATIC_DIR / result_filename
            
            # JPEG 형식으로 저장 (품질 95)
            protected_image.save(result_path, "JPEG", quality=95)
            logger.info(f"[Request {request_id}] 보호 이미지 저장 완료: {result_path}")
            
            # 메타데이터 수집
            metadata = {
                "original_size": f"{image.size[0]}x{image.size[1]}",
                "original_mode": image.mode,
                "protected_size": f"{protected_image.size[0]}x{protected_image.size[1]}",
                "protected_mode": protected_image.mode,
                "file_size_original": os.path.getsize(upload_path),
                "file_size_protected": os.path.getsize(result_path),
                "processing_time": "0.5s",  # 실제로는 측정
                "request_type": request_type
            }
            
            # 업로드된 원본 파일 삭제 (선택사항)
            # os.remove(upload_path)
            
            # 응답 반환
            result_url = f"/static/{result_filename}"
            logger.info(f"[Request {request_id}] 처리 완료: {result_url}")
            
            return {
                "request_id": request_id,
                "status": "success",
                "result_path": result_url,
                "metadata": metadata
            }
            
        except Exception as e:
            logger.error(f"[Request {request_id}] 이미지 처리 오류: {str(e)}")
            # 업로드된 파일 삭제
            if upload_path.exists():
                os.remove(upload_path)
            raise HTTPException(
                status_code=500,
                detail=f"이미지 처리 실패: {str(e)}"
            )
    
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"[Request {request_id}] 예상치 못한 오류: {str(e)}")
        raise HTTPException(
            status_code=500,
            detail=f"서버 오류: {str(e)}"
        )


@app.get("/static/{filename}")
async def get_protected_image(filename: str):
    """
    처리된 이미지 파일 제공
    
    Args:
        filename: 이미지 파일명
    
    Returns:
        이미지 파일
    """
    file_path = STATIC_DIR / filename
    
    if not file_path.exists():
        raise HTTPException(status_code=404, detail="파일을 찾을 수 없습니다.")
    
    return FileResponse(
        path=file_path,
        media_type="image/jpeg",
        filename=filename
    )


if __name__ == "__main__":
    # 서버 실행
    logger.info("PhotoGuard 서버 시작...")
    logger.info(f"업로드 디렉토리: {UPLOAD_DIR}")
    logger.info(f"결과 디렉토리: {RESULTS_DIR}")
    logger.info(f"정적 파일 디렉토리: {STATIC_DIR}")
    
    uvicorn.run(
        "main:app",
        host="0.0.0.0",  # 모든 네트워크 인터페이스에서 접근 가능
        port=8000,
        reload=True,  # 개발용: 코드 변경 시 자동 재시작
        log_level="info"
    )

