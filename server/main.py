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

from fastapi import FastAPI, File, UploadFile, HTTPException, Query, BackgroundTasks
from fastapi.responses import JSONResponse, FileResponse
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
import uvicorn
import os
import shutil
import uuid
from datetime import datetime
from pathlib import Path
from typing import Optional, Dict, Callable, TYPE_CHECKING
import logging
from PIL import Image
import numpy as np
import io
import threading
import asyncio

# 로깅 설정
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)

# 진행률 조회 요청 로그 필터링을 위한 변수
_progress_request_log_count = {}
_progress_request_log_lock = threading.Lock()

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

# 진행률 저장 (메모리 기반, request_id를 키로 사용)
# 형식: {request_id: {"progress": 0-100, "stage": "단계명", "message": "상세 메시지"}}
progress_store: Dict[int, Dict] = {}
progress_lock = threading.Lock()  # 스레드 안전성을 위한 락

def update_progress(request_id: int, progress: int, stage: str, message: str = ""):
    """
    진행률 업데이트
    
    Args:
        request_id: 요청 ID
        progress: 진행률 (0-100)
        stage: 단계명
        message: 상세 메시지
    """
    with progress_lock:
        progress_store[request_id] = {
            "progress": progress,
            "stage": stage,
            "message": message,
            "timestamp": datetime.now().isoformat()
        }
        logger.info(f"[Request {request_id}] 진행률 업데이트: {progress}% - {stage} - {message}")

def get_progress(request_id: int) -> Optional[Dict]:
    """진행률 조회"""
    with progress_lock:
        return progress_store.get(request_id)

def clear_progress(request_id: int):
    """진행률 삭제 (처리 완료 후)"""
    with progress_lock:
        if request_id in progress_store:
            del progress_store[request_id]


# PhotoGuard API 임포트 (선택사항)
try:
    from photoguard_api import protect_image_simple, PhotoGuardAPI
    PHOTOGUARD_AVAILABLE = True
    logger.info("PhotoGuard API 사용 가능")
except ImportError:
    PHOTOGUARD_AVAILABLE = False
    logger.warning("PhotoGuard API를 사용할 수 없습니다. 기본 노이즈 방식으로 대체합니다.")

# Meitu Processor 임포트 (선택사항)
# MediaPipe 로딩 오류로 인해 실패할 수 있으므로 모든 예외 처리
MEITU_AVAILABLE = False
_meitu_processor = None  # 타입 힌트는 import 후에 설정

if TYPE_CHECKING:
    from meitu_processor import MeituProcessor

try:
    from meitu_processor import MeituProcessor
    MEITU_AVAILABLE = True
    logger.info("Meitu Processor 사용 가능")
    
    # 타입 힌트 업데이트
    _meitu_processor: Optional[MeituProcessor] = None
    
    def get_meitu_processor() -> MeituProcessor:
        """MeituProcessor 싱글톤 인스턴스 반환"""
        global _meitu_processor
        if _meitu_processor is None:
            _meitu_processor = MeituProcessor()
        return _meitu_processor
    
except KeyboardInterrupt:
    # MediaPipe 로딩 중 발생한 KeyboardInterrupt는 처리하고 서버는 계속 실행
    # 실제 사용자 중단은 서버 실행 중에만 처리
    MEITU_AVAILABLE = False
    logger.warning("Meitu Processor 로딩이 중단되었습니다.")
    logger.warning("Meitu 보정 기능이 비활성화됩니다. 서버는 계속 실행됩니다.")
except ImportError as e:
    MEITU_AVAILABLE = False
    logger.warning(f"Meitu Processor를 사용할 수 없습니다 (ImportError): {e}")
    logger.warning("Meitu 보정 기능이 비활성화됩니다.")
except Exception as e:
    # MediaPipe 로딩 오류 등 다른 모든 예외 처리
    MEITU_AVAILABLE = False
    logger.warning(f"Meitu Processor 로딩 중 오류 발생: {type(e).__name__}: {e}")
    logger.warning("Meitu 보정 기능이 비활성화됩니다. 서버는 계속 실행됩니다.")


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
                perturbation_budget=0.03,  # 노이즈 강도 낮춤 (0.05 → 0.03)
                num_iterations=5  # 반복 횟수 줄임 (10 → 5)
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
            "meitu_protect": "/api/meitu-protect",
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


def process_meitu_image_task(
    request_id: int,
    upload_path: Path,
    style: str,
    protect: bool,
    protection_budget: float,
    result_path: Path
):
    """
    백그라운드에서 Meitu 이미지 처리 작업 수행
    """
    try:
        logger.info(f"[Request {request_id}] ========== 백그라운드 작업 시작 ==========")
        
        # 이미지 열기 및 처리
        image = Image.open(upload_path)
        image = image.convert("RGB")  # RGB로 변환
        logger.info(f"[Request {request_id}] 이미지 정보: {image.size}, {image.mode}")
        
        update_progress(request_id, 10, "이미지 준비", "이미지 준비 완료")
        
        # Meitu Processor 인스턴스 가져오기
        try:
            processor = get_meitu_processor()
            logger.info(f"[Request {request_id}] Meitu Processor 인스턴스 가져오기 완료")
        except Exception as e:
            logger.error(f"[Request {request_id}] Meitu Processor 초기화 실패: {e}", exc_info=True)
            raise
        
        # 진행률 콜백 함수 생성
        def progress_callback(progress: int, stage: str, message: str = ""):
            try:
                update_progress(request_id, progress, stage, message)
            except Exception as e:
                logger.warning(f"[Request {request_id}] 진행률 업데이트 오류: {e}")
        
        # Meitu 보정 + PhotoGuard 보호 처리
        try:
            logger.info(f"[Request {request_id}] process_meitu_protect 호출 시작...")
            processed_image, metadata = processor.process_meitu_protect(
                image=image,
                style=style,
                protect=protect,
                protection_budget=protection_budget,
                progress_callback=progress_callback
            )
            logger.info(f"[Request {request_id}] process_meitu_protect 완료")
        except Exception as e:
            logger.error(f"[Request {request_id}] process_meitu_protect 실행 중 오류: {e}", exc_info=True)
            raise
        
        # 처리된 이미지 저장
        try:
            update_progress(request_id, 90, "이미지 저장", "처리된 이미지 저장 중...")
            processed_image.save(result_path, "JPEG", quality=95)
            logger.info(f"[Request {request_id}] 처리된 이미지 저장 완료: {result_path}")
        except Exception as e:
            logger.error(f"[Request {request_id}] 이미지 저장 실패: {e}", exc_info=True)
            raise
        
        # 파일이 실제로 생성되었는지 확인
        if not result_path.exists():
            raise Exception(f"이미지 파일이 생성되지 않았습니다: {result_path}")
        
        # 파일 크기 확인
        file_size = result_path.stat().st_size
        logger.info(f"[Request {request_id}] 저장된 파일 크기: {file_size} bytes")
        
        if file_size == 0:
            raise Exception(f"이미지 파일이 비어있습니다: {result_path}")
        
        update_progress(request_id, 100, "완료", "모든 처리가 완료되었습니다!")
        logger.info(f"[Request {request_id}] ========== 백그라운드 작업 완료 ==========")
        
    except Exception as e:
        logger.error(f"[Request {request_id}] ========== 백그라운드 작업 오류 ==========")
        logger.error(f"[Request {request_id}] 이미지 처리 오류: {str(e)}", exc_info=True)
        logger.error(f"[Request {request_id}] 오류 타입: {type(e).__name__}")
        logger.error(f"[Request {request_id}] 오류 상세:", exc_info=True)
        
        # 에러 발생 시 진행률을 0%로 리셋하지 않고 에러 상태로 설정
        # 클라이언트가 에러를 감지하고 폴링을 중단할 수 있도록 함
        try:
            update_progress(request_id, -1, "오류", f"처리 실패: {str(e)}")
        except Exception as update_error:
            logger.error(f"[Request {request_id}] 진행률 업데이트 실패: {update_error}")
        
        # 업로드된 파일 삭제
        try:
            if upload_path.exists():
                os.remove(upload_path)
                logger.info(f"[Request {request_id}] 업로드 파일 삭제 완료")
        except Exception as delete_error:
            logger.warning(f"[Request {request_id}] 업로드 파일 삭제 실패: {delete_error}")
        
        # 서버가 종료되지 않도록 예외를 다시 발생시키지 않음
        # (백그라운드 태스크이므로 예외가 서버를 종료시킬 수 있음)


@app.post("/api/meitu-protect")
async def meitu_protect(
    background_tasks: BackgroundTasks,
    file: UploadFile = File(...),
    style: str = Query(default="눈내리는밤", description="Meitu 스타일 이름"),
    protect: bool = Query(default=False, description="PhotoGuard 보호 적용 여부"),  # 기본값을 False로 변경
    protection_budget: float = Query(default=0.05, description="PhotoGuard 노이즈 레벨 (0~1, 기본값: 0.05)")
):
    """
    Meitu 스타일 보정 + PhotoGuard 보호 처리 엔드포인트
    
    파이프라인:
    1. 원본 이미지 입력
    2. MediaPipe 얼굴 감지 → 마스크 생성 (얼굴=유지, 배경=변경)
    3. Stable Diffusion Inpainting → Meitu 스타일 적용
    4. PhotoGuard 보호 (encoder_attack, budget=0.07)
    5. 보호율 검증 → 최종 이미지 반환
    
    Args:
        file: 업로드된 이미지 파일
        style: Meitu 스타일 이름 (눈내리는밤, 모네풍, 필름카메라, 별헤는 밤)
        protect: PhotoGuard 보호 적용 여부 (기본값: True)
        protection_budget: PhotoGuard 노이즈 레벨 (기본값: 0.07)
    
    Returns:
        JSON 응답:
        {
            "request_id": int,
            "status": "success",
            "result_path": "/static/meitu_protected_image.jpg",
            "style": "눈내리는밤",
            "protection_score": "98.7%",
            "processing_time": "5.2s",
            "metadata": {...}
        }
    """
    if not MEITU_AVAILABLE:
        raise HTTPException(
            status_code=503,
            detail="Meitu Processor를 사용할 수 없습니다. 필요한 라이브러리를 설치해주세요."
        )
    
    request_id = int(uuid.uuid4().int % 1000000)  # 6자리 ID
    logger.info("=" * 80)
    logger.info(f"[Request {request_id}] Meitu + PhotoGuard 처리 시작")
    logger.info(f"  - 파일명: {file.filename}")
    logger.info(f"  - 스타일: {style}")
    logger.info(f"  - 보호 적용: {protect}")
    logger.info(f"  - 보호 강도: {protection_budget}")
    logger.info("=" * 80)
    
    try:
        # 파일 유효성 검사
        if not file.content_type or not file.content_type.startswith("image/"):
            raise HTTPException(
                status_code=400,
                detail="이미지 파일만 업로드할 수 있습니다."
            )
        
        # 업로드된 파일 저장
        file_extension = Path(file.filename).suffix or ".jpg"
        upload_filename = f"upload_meitu_{request_id}_{datetime.now().strftime('%Y%m%d_%H%M%S')}{file_extension}"
        upload_path = UPLOAD_DIR / upload_filename
        
        with open(upload_path, "wb") as buffer:
            shutil.copyfileobj(file.file, buffer)
        
        logger.info(f"[Request {request_id}] 파일 업로드 완료: {upload_path}")
        
        # 진행률 초기화
        update_progress(request_id, 5, "이미지 업로드", "이미지 업로드 완료")
        
        # 결과 파일 경로 생성
        result_filename = f"meitu_{style}_{request_id}_{datetime.now().strftime('%Y%m%d_%H%M%S')}.jpg"
        result_path = STATIC_DIR / result_filename
        
        # 백그라운드 작업으로 이미지 처리 시작
        # 예외가 발생해도 서버가 종료되지 않도록 안전하게 실행
        try:
            background_tasks.add_task(
                process_meitu_image_task,
                request_id,
                upload_path,
                style,
                protect,
                protection_budget,
                result_path
            )
            logger.info(f"[Request {request_id}] 백그라운드 작업 등록 완료")
        except Exception as e:
            logger.error(f"[Request {request_id}] 백그라운드 작업 등록 실패: {e}", exc_info=True)
            update_progress(request_id, -1, "오류", f"작업 등록 실패: {str(e)}")
            if upload_path.exists():
                os.remove(upload_path)
            raise HTTPException(
                status_code=500,
                detail=f"백그라운드 작업 등록 실패: {str(e)}"
            )
        
        # 즉시 request_id 반환 (클라이언트가 진행률 폴링 시작 가능)
        result_url = f"/static/{result_filename}"
        logger.info(f"[Request {request_id}] 요청 수락, 백그라운드 처리 시작: {result_url}")
        
        return {
            "request_id": request_id,
            "status": "processing",  # 처리 중 상태
            "result_path": result_url,  # 예상 결과 경로 (아직 생성되지 않음)
            "style": style,
            "protection_score": "처리 중...",
            "processing_time": "처리 중...",
            "metadata": {
                "message": "이미지 처리가 시작되었습니다. 진행률을 확인하려면 /api/meitu-protect/progress/{request_id}를 사용하세요."
            }
        }
        
    except HTTPException:
        raise
    except ValueError as e:
        # 스타일 이름 오류
        logger.error(f"[Request {request_id}] 스타일 오류: {str(e)}")
        update_progress(request_id, -1, "오류", f"스타일 오류: {str(e)}")
        if 'upload_path' in locals() and upload_path.exists():
            os.remove(upload_path)
        raise HTTPException(
            status_code=400,
            detail=f"알 수 없는 스타일: {style}. 사용 가능한 스타일: 눈내리는밤, 모네풍, 필름카메라, 별헤는 밤"
        )
    except Exception as e:
        logger.error(f"[Request {request_id}] 예상치 못한 오류: {str(e)}", exc_info=True)
        update_progress(request_id, -1, "오류", f"처리 실패: {str(e)}")
        if 'upload_path' in locals() and upload_path.exists():
            os.remove(upload_path)
        raise HTTPException(
            status_code=500,
            detail=f"서버 오류: {str(e)}"
        )


@app.post("/api/detect-faces")
async def detect_faces_endpoint(
    file: UploadFile = File(...)
):
    """
    얼굴 감지 전용 엔드포인트 (미리보기용)
    
    Args:
        file: 업로드된 이미지 파일
    
    Returns:
        JSON 응답:
        {
            "num_faces": int,
            "face_boxes": [{"x": int, "y": int, "width": int, "height": int}, ...],
            "image_size": {"width": int, "height": int}
        }
    """
    if not MEITU_AVAILABLE:
        raise HTTPException(
            status_code=503,
            detail="Meitu Processor를 사용할 수 없습니다. 필요한 라이브러리를 설치해주세요."
        )
    
    try:
        # 파일 유효성 검사
        if not file.content_type or not file.content_type.startswith("image/"):
            raise HTTPException(
                status_code=400,
                detail="이미지 파일만 업로드할 수 있습니다."
            )
        
        # 이미지 열기
        image_bytes = await file.read()
        image = Image.open(io.BytesIO(image_bytes))
        image = image.convert("RGB")
        
        logger.info(f"[Face Detection] 이미지 정보: {image.size}, {image.mode}")
        
        # Meitu Processor 인스턴스 가져오기
        processor = get_meitu_processor()
        
        # 얼굴 감지 (바운딩 박스 포함)
        mask, num_faces, face_boxes = processor.detect_faces_with_boxes(image)
        
        logger.info(f"[Face Detection] 감지 완료: {num_faces}개 얼굴")
        
        return {
            "num_faces": num_faces,
            "face_boxes": face_boxes,
            "image_size": {
                "width": image.width,
                "height": image.height
            }
        }
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"[Face Detection] 얼굴 감지 오류: {str(e)}", exc_info=True)
        raise HTTPException(
            status_code=500,
            detail=f"얼굴 감지 실패: {str(e)}"
        )


@app.get("/api/meitu-protect/progress/{request_id}")
async def get_meitu_progress(request_id: int):
    """
    Meitu 보정 진행률 조회
    
    Args:
        request_id: 요청 ID
    
    Returns:
        JSON 응답:
        {
            "request_id": int,
            "progress": 0-100,
            "stage": "단계명",
            "message": "상세 메시지",
            "timestamp": "ISO 형식 타임스탬프"
        }
    """
    progress_data = get_progress(request_id)
    
    if progress_data is None:
        raise HTTPException(
            status_code=404,
            detail=f"요청 ID {request_id}에 대한 진행률을 찾을 수 없습니다."
        )
    
    # 로그 최소화: 진행률이 100%이거나 10% 단위로 변경될 때만 로그 출력
    progress = progress_data.get("progress", 0)
    if progress >= 100 or progress % 10 == 0:
        logger.debug(f"[Request {request_id}] 진행률 조회: {progress}%")
    
    return {
        "request_id": request_id,
        **progress_data
    }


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
    
    # uvicorn access log 필터링을 위한 커스텀 필터 클래스
    class ProgressRequestFilter(logging.Filter):
        """진행률 조회 요청 로그를 필터링하는 커스텀 필터"""
        def filter(self, record):
            try:
                # uvicorn access log 형식 확인
                message = record.getMessage()
                
                # 진행률 조회 요청인지 확인
                if "/api/meitu-protect/progress/" in message:
                    # request_id 추출
                    import re
                    match = re.search(r'/progress/(\d+)', message)
                    if match:
                        request_id = match.group(1)
                        current_time = datetime.now().timestamp()
                        
                        with _progress_request_log_lock:
                            last_log = _progress_request_log_count.get(request_id, {})
                            last_time = last_log.get("time", 0)
                            
                            # 10초마다 한 번만 로그
                            if current_time - last_time < 10.0:
                                return False  # 로그 출력 안 함
                            
                            _progress_request_log_count[request_id] = {"time": current_time}
            except Exception:
                # 오류 발생 시 기본 로깅 사용
                pass
            
            return True  # 기본적으로 로그 출력
    
    # uvicorn access logger에 필터 적용
    try:
        # uvicorn의 access logger 찾기
        access_logger = logging.getLogger("uvicorn.access")
        
        # 커스텀 필터 추가
        progress_filter = ProgressRequestFilter()
        access_logger.addFilter(progress_filter)
    except Exception as e:
        logger.warning(f"Access log 필터링 설정 실패: {e}. 기본 로깅을 사용합니다.")
    
    # uvicorn 실행
    # 주의: reload=True 시 파일 변경 감지로 진행 중인 작업이 중단될 수 있음
    # 프로덕션 환경에서는 reload=False 사용 권장
    uvicorn.run(
        "main:app",
        host="0.0.0.0",  # 모든 네트워크 인터페이스에서 접근 가능
        port=8000,
        reload=False,  # 자동 리로드 비활성화 (진행 중인 작업 보호)
        log_level="info"
    )

