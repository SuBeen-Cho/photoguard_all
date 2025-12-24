"""
Meitu 스타일 보정 처리 모듈
MediaPipe 얼굴 감지 + Stable Diffusion Inpainting + PhotoGuard 보호 파이프라인
"""

import torch
import numpy as np
from PIL import Image, ImageDraw
from typing import Optional, Tuple, Dict, Callable
import logging
import time
from pathlib import Path

logger = logging.getLogger(__name__)

# MediaPipe 임포트 (선택사항)
# MediaPipe는 로딩 중 다양한 오류가 발생할 수 있으므로 모든 예외를 처리
# 특히 내부 모듈 로딩 중 발생하는 오류를 안전하게 처리
MEDIAPIPE_AVAILABLE = False
mp = None

try:
    # MediaPipe import 시도
    import mediapipe as mp
    # MediaPipe가 성공적으로 import되었는지 확인
    # 실제로 사용 가능한지 테스트 (내부 모듈 로딩 확인)
    try:
        _ = mp.solutions.face_detection
        MEDIAPIPE_AVAILABLE = True
        logger.info("MediaPipe 사용 가능")
    except (AttributeError, ImportError, ModuleNotFoundError) as e:
        # MediaPipe는 import되었지만 내부 모듈이 로드되지 않음
        MEDIAPIPE_AVAILABLE = False
        mp = None
        logger.warning(f"MediaPipe는 설치되어 있지만 내부 모듈 로딩 실패: {e}")
        logger.warning("MediaPipe를 재설치해보세요: pip uninstall mediapipe && pip install mediapipe")
except KeyboardInterrupt:
    # 사용자가 실제로 중단한 경우에만 다시 발생시킴
    # 하지만 MediaPipe 로딩 중 발생한 KeyboardInterrupt는 처리
    MEDIAPIPE_AVAILABLE = False
    mp = None
    logger.warning("MediaPipe 로딩이 중단되었습니다.")
    # 서버는 계속 실행되도록 함 (KeyboardInterrupt를 다시 발생시키지 않음)
except ImportError as e:
    MEDIAPIPE_AVAILABLE = False
    mp = None
    logger.warning(f"MediaPipe를 사용할 수 없습니다. 얼굴 감지가 제한될 수 있습니다.")
    logger.warning(f"ImportError 상세: {str(e)}")
    logger.warning("MediaPipe 설치 방법: pip install mediapipe")
except (AttributeError, ModuleNotFoundError, OSError, RuntimeError) as e:
    MEDIAPIPE_AVAILABLE = False
    mp = None
    logger.warning(f"MediaPipe 로드 중 오류 발생: {str(e)}")
    logger.warning(f"오류 타입: {type(e).__name__}")
    logger.warning("MediaPipe가 제대로 설치되지 않았을 수 있습니다.")
    logger.warning("MediaPipe 없이도 서버는 실행됩니다. Meitu 보정 기능만 제한됩니다.")
except Exception as e:
    # 모든 다른 예외도 처리 (MediaPipe 내부 오류, 프로토콜 버퍼 오류 등)
    MEDIAPIPE_AVAILABLE = False
    mp = None
    logger.warning(f"MediaPipe 로드 중 예상치 못한 오류 발생: {str(e)}")
    logger.warning(f"오류 타입: {type(e).__name__}")
    logger.warning("MediaPipe 없이도 서버는 실행됩니다. Meitu 보정 기능만 제한됩니다.")
    logger.warning("MediaPipe 문제 해결: pip uninstall protobuf mediapipe && pip install protobuf==3.20.3 mediapipe")

# Diffusers 임포트 (선택사항)
try:
    from diffusers import StableDiffusionInpaintPipeline
    DIFFUSERS_AVAILABLE = True
    logger.info("Diffusers 사용 가능")
except ImportError:
    DIFFUSERS_AVAILABLE = False
    logger.warning("Diffusers를 사용할 수 없습니다. Inpainting이 제한될 수 있습니다.")


# Meitu 스타일 딕셔너리 (토큰 길이 최적화: 절반으로 축소, 핵심 내용 유지)
MEITU_STYLES = {
    "눈내리는밤": """
        snow falling night background, winter wonderland,
        deep blue moonlight, snowflakes drifting,
        distant city lights with soft bokeh,
        frost-covered trees, serene winter atmosphere,
        cinematic depth, cool blue white palette, 8k quality
    """.strip(),
    # 한국어 번역: 눈 내리는 밤 배경, 겨울 동화,
    # 깊은 파란 달빛, 떨어지는 눈송이,
    # 부드러운 보케가 있는 멀리 떨어진 도시 불빛,
    # 서리가 덮인 나무, 고요한 겨울 분위기,
    # 영화적인 심도, 차가운 파란 흰색 팔레트, 8k 품질
    
    "모네풍": """
        impressionist Monet style background,
        soft brushstrokes, pastel colors lavender pink mint,
        garden with blooming flowers, water reflection,
        dappled sunlight, artistic blurred background,
        romantic peaceful atmosphere, 8k quality
    """.strip(),
    # 한국어 번역: 인상파 모네 스타일 배경,
    # 부드러운 붓 터치, 파스텔 색상 라벤더 핑크 민트,
    # 꽃이 피는 정원, 물 반사,
    # 반짝이는 햇빛, 예술적인 흐릿한 배경,
    # 로맨틱하고 평화로운 분위기, 8k 품질
    
    "우주": """
        deep space background, dark cosmic void,
        distant planets and stars scattered across space,
        nebula clouds and stardust, milky way galaxy in distance,
        realistic space atmosphere, natural cosmic scene,
        high resolution, background clearly separated from subject
    """.strip(),
    # 한국어 번역: 깊은 우주 배경, 어두운 우주 공허,
    # 우주 곳곳에 흩어진 먼 행성들과 별들,
    # 성운 구름과 별가루, 멀리 보이는 은하수,
    # 현실적인 우주 분위기, 자연스러운 우주 장면,
    # 고해상도, 배경이 피사체와 명확히 분리됨
    
    "레트로 퓨쳐리즘": """
        city nightscape background,
        neon signs and cartoon-style glowing billboards,
        retro-futurism aesthetic, vibrant electric colors,
        stylized urban atmosphere, high resolution, background clearly separated from subject
    """.strip()
    # 한국어 번역: 도시 야경 배경,
    # 네온 간판과 카툰 스타일의 빛나는 광고판,
    # 레트로 퓨쳐리즘 미학, 생생한 전기 색상,
    # 스타일화된 도시 분위기, 고해상도, 배경이 피사체와 명확히 분리됨
}


class MeituProcessor:
    """Meitu 스타일 보정 처리 클래스"""
    
    def __init__(
        self,
        device: Optional[str] = None,
        use_half_precision: bool = True
    ):
        """
        MeituProcessor 초기화
        
        Args:
            device: 사용할 디바이스 ("cuda", "cpu", None=자동)
            use_half_precision: float16 사용 여부
        """
        self.device = device or ("cuda" if torch.cuda.is_available() else "cpu")
        self.use_half_precision = use_half_precision and (self.device != "cpu")
        
        # MediaPipe 얼굴 감지 초기화
        self.face_detection = None
        if MEDIAPIPE_AVAILABLE and mp is not None:
            try:
                mp_face_detection = mp.solutions.face_detection
                self.face_detection = mp_face_detection.FaceDetection(
                    model_selection=0,  # 0: 단거리 (더 민감함), 1: 중거리
                    min_detection_confidence=0.2  # 감지율 향상을 위해 더 낮춤 (0.3 -> 0.2)
                )
                logger.info("MediaPipe 얼굴 감지 초기화 완료")
            except Exception as e:
                logger.warning(f"MediaPipe 초기화 실패: {e}")
                logger.warning("얼굴 감지 없이 진행합니다.")
                self.face_detection = None
        
        # Inpainting 파이프라인 (지연 로딩)
        self.inpaint_pipe = None
        
        logger.info(f"MeituProcessor 초기화 완료 (device: {self.device})")
    
    def _load_inpaint_pipeline(self):
        """Inpainting 파이프라인 로드 (지연 로딩)"""
        if self.inpaint_pipe is None and DIFFUSERS_AVAILABLE:
            logger.info("Inpainting 파이프라인 로드 시작...")
            start_time = time.time()
            
            torch_dtype = torch.float16 if self.use_half_precision else torch.float32
            
            self.inpaint_pipe = StableDiffusionInpaintPipeline.from_pretrained(
                "runwayml/stable-diffusion-inpainting",
                torch_dtype=torch_dtype,
                safety_checker=None,
                requires_safety_checker=False
            )
            self.inpaint_pipe = self.inpaint_pipe.to(self.device)
            self.inpaint_pipe.enable_attention_slicing()
            
            # 더 나은 스케줄러 사용 (고품질 생성)
            try:
                from diffusers import DPMSolverMultistepScheduler
                self.inpaint_pipe.scheduler = DPMSolverMultistepScheduler.from_config(
                    self.inpaint_pipe.scheduler.config
                )
                logger.info("  - DPMSolverMultistepScheduler 사용 (고품질 생성)")
            except Exception as e:
                logger.warning(f"DPMSolverMultistepScheduler 설정 실패: {e}. 기본 스케줄러 사용")
            
            load_time = time.time() - start_time
            logger.info(f"Inpainting 파이프라인 로드 완료 ({load_time:.2f}초)")
    
    def detect_faces_with_boxes(self, image: Image.Image) -> Tuple[Image.Image, int, list]:
        """
        MediaPipe를 사용하여 얼굴 감지, 마스크 생성 및 바운딩 박스 정보 반환
        
        Args:
            image: 입력 이미지 (PIL Image)
        
        Returns:
            (mask_image, num_faces, face_boxes): 
            - mask_image: 마스크 이미지 (얼굴=검정, 배경=흰색)
            - num_faces: 감지된 얼굴 수
            - face_boxes: 얼굴 바운딩 박스 리스트 [{"x": int, "y": int, "width": int, "height": int}, ...]
        """
        logger.info("=" * 80)
        logger.info("[단계 1] MediaPipe 얼굴 감지 시작 (바운딩 박스 포함)")
        logger.info(f"  - 입력 이미지 크기: {image.size}")
        logger.info(f"  - 입력 이미지 모드: {image.mode}")
        
        start_time = time.time()
        
        if not MEDIAPIPE_AVAILABLE or self.face_detection is None:
            logger.warning("MediaPipe를 사용할 수 없습니다. 전체 이미지에 마스크를 적용합니다.")
            mask = Image.new("RGB", image.size, (255, 255, 255))
            logger.info("  - 얼굴 감지 스킵: 전체 배경 마스크 생성")
            return mask, 0, []
        
        # RGB로 변환
        image_rgb = image.convert("RGB")
        
        # 얼굴 감지율 향상을 위해 이미지 크기 조정
        original_size = image_rgb.size
        max_size = 1024
        image_for_detection = image_rgb
        
        if max(original_size) > max_size:
            scale = max_size / max(original_size)
            new_size = (int(original_size[0] * scale), int(original_size[1] * scale))
            image_for_detection = image_rgb.resize(new_size, Image.LANCZOS)
            logger.info(f"  - 얼굴 감지를 위해 이미지 리사이즈: {original_size} -> {new_size}")
        
        image_np = np.array(image_for_detection)
        logger.info(f"  - 이미지 배열 shape: {image_np.shape}")
        
        # 얼굴 감지
        results = self.face_detection.process(image_np)
        
        detection_time = time.time() - start_time
        logger.info(f"  - 얼굴 감지 완료 ({detection_time:.3f}초)")
        
        # 마스크 생성 (배경=흰색, 얼굴=검정)
        mask = Image.new("RGB", image.size, (255, 255, 255))
        face_boxes = []
        
        if results.detections:
            num_faces = len(results.detections)
            logger.info(f"  - 감지된 얼굴 수: {num_faces}개")
            
            draw = ImageDraw.Draw(mask)
            
            for idx, detection in enumerate(results.detections):
                # 바운딩 박스 추출
                bbox = detection.location_data.relative_bounding_box
                
                # 얼굴 감지에 사용한 이미지 크기에 맞춰 좌표 계산
                if max(original_size) > max_size:
                    scale_factor = max(original_size) / max_size
                    x = int(bbox.xmin * image_for_detection.width * scale_factor)
                    y = int(bbox.ymin * image_for_detection.height * scale_factor)
                    w = int(bbox.width * image_for_detection.width * scale_factor)
                    h = int(bbox.height * image_for_detection.height * scale_factor)
                else:
                    x = int(bbox.xmin * image.width)
                    y = int(bbox.ymin * image.height)
                    w = int(bbox.width * image.width)
                    h = int(bbox.height * image.height)
                
                # 원본 바운딩 박스 저장 (패딩 없이)
                face_boxes.append({
                    "x": x,
                    "y": y,
                    "width": w,
                    "height": h
                })
                
                # 마스크 영역 확장 (얼굴 주변도 보호) - 패딩 조정 (얼굴만 정확히 보호)
                padding = int(min(w, h) * 0.2)  # 20% 패딩 (25% → 20%로 감소, 얼굴 영역만 정확히 보호)
                x_padded = max(0, x - padding)
                y_padded = max(0, y - padding)
                w_padded = min(image.width - x_padded, w + padding * 2)
                h_padded = min(image.height - y_padded, h + padding * 2)
                
                # 얼굴 영역을 검정색으로 (유지 영역)
                draw.rectangle([x_padded, y_padded, x_padded + w_padded, y_padded + h_padded], fill=(0, 0, 0))
                
                logger.info(f"  - 얼굴 {idx+1}: 위치=({x}, {y}), 크기=({w}, {h}), 패딩={padding}")
        else:
            num_faces = 0
            logger.warning("  - 얼굴이 감지되지 않았습니다. 전체 배경에 스타일을 적용합니다.")
        
        mask_time = time.time() - start_time
        logger.info(f"[단계 1 완료] 얼굴 감지 및 마스크 생성 완료 (총 {mask_time:.3f}초)")
        logger.info("=" * 80)
        
        return mask, num_faces, face_boxes
    
    def _apply_retro_futurism_overlay(self, image: Image.Image) -> Image.Image:
        """
        레트로 퓨쳐리즘 스타일용 블루 오버레이 블렌딩 및 대비 조정
        
        Args:
            image: 입력 이미지
            
        Returns:
            블루 오버레이가 적용된 이미지
        """
        try:
            from PIL import ImageEnhance
            
            # 이미지를 numpy 배열로 변환
            img_array = np.array(image.convert("RGB"))
            
            # 블루 오버레이 생성 (채도 낮춘 블루 톤: 회색에 가까운 블루)
            # 원본: R=25, G=80, B=140 -> 채도 낮춘 버전: R=60, G=100, B=130
            blue_overlay = np.zeros_like(img_array)
            blue_overlay[:, :, 0] = 60   # R (더 높여서 채도 낮춤)
            blue_overlay[:, :, 1] = 100  # G (약간 높여서 채도 낮춤)
            blue_overlay[:, :, 2] = 130  # B (약간 낮춰서 채도 낮춤)
            
            # 블루 오버레이 블렌딩 (50% 블루 오버레이, 50% 원본) - 블루 느낌 줄임
            blend_factor = 0.5
            img_array = img_array.astype(np.float32)
            blue_overlay = blue_overlay.astype(np.float32)
            
            blended = img_array * (1 - blend_factor) + blue_overlay * blend_factor
            img_array = np.clip(blended, 0, 255).astype(np.uint8)
            
            # PIL Image로 변환
            result_image = Image.fromarray(img_array, mode="RGB")
            
            # 대비 조정 (대비 더 높게 증가)
            enhancer = ImageEnhance.Contrast(result_image)
            result_image = enhancer.enhance(1.4)  # 40% 대비 증가
            
            logger.info("  - 레트로 퓨쳐리즘 블루 오버레이 및 대비 조정 완료 (채도 낮춤, 대비 증가)")
            return result_image
        except Exception as e:
            logger.warning(f"레트로 퓨쳐리즘 오버레이 적용 실패: {e}. 원본 이미지 반환")
            return image
    
    def _enhance_image_quality(self, image: Image.Image) -> Image.Image:
        """
        이미지 품질 향상 후처리
        
        Args:
            image: 입력 이미지
            
        Returns:
            품질 향상된 이미지
        """
        try:
            from PIL import ImageFilter, ImageEnhance
            
            # 1. 샤프닝 (약간만 적용)
            image = image.filter(ImageFilter.UnsharpMask(radius=1, percent=100, threshold=3))
            
            # 2. 대비 향상 (약간만)
            enhancer = ImageEnhance.Contrast(image)
            image = enhancer.enhance(1.05)  # 5% 대비 증가
            
            # 3. 선명도 향상 (약간만)
            enhancer = ImageEnhance.Sharpness(image)
            image = enhancer.enhance(1.1)  # 10% 선명도 증가
            
            logger.info("  - 이미지 품질 향상 후처리 완료")
            return image
        except Exception as e:
            logger.warning(f"이미지 품질 향상 실패: {e}. 원본 이미지 반환")
            return image
    
    def _truncate_prompt(self, prompt: str, max_tokens: int = 77) -> str:
        """
        프롬프트를 CLIP 토크나이저의 최대 길이(77 토큰)로 자르기
        
        Args:
            prompt: 원본 프롬프트
            max_tokens: 최대 토큰 수 (기본값: 77, CLIP 최대 길이)
        
        Returns:
            잘린 프롬프트
        """
        if not DIFFUSERS_AVAILABLE or self.inpaint_pipe is None:
            # 파이프라인이 로드되지 않았으면 간단히 문자 수로 자르기
            # 대략 1 토큰 = 1.3 문자 (영어 기준)
            max_chars = int(max_tokens * 1.3)
            if len(prompt) > max_chars:
                logger.warning(f"프롬프트가 너무 깁니다 ({len(prompt)} 문자). {max_chars} 문자로 자릅니다.")
                return prompt[:max_chars].strip()
            return prompt
        
        try:
            # 토크나이저로 실제 토큰 수 확인
            tokens = self.inpaint_pipe.tokenizer(
                prompt,
                padding=False,
                truncation=False,
                return_tensors="pt"
            )
            token_count = tokens.input_ids.shape[1]
            
            logger.info(f"  - 프롬프트 토큰 수: {token_count} (최대: {max_tokens})")
            
            if token_count <= max_tokens:
                return prompt
            
            # 토큰 수가 초과하면 자르기
            logger.warning(f"프롬프트가 너무 깁니다 ({token_count} 토큰). {max_tokens} 토큰으로 자릅니다.")
            
            # 토크나이저로 자르기 (truncation=True)
            truncated = self.inpaint_pipe.tokenizer(
                prompt,
                padding=False,
                truncation=True,
                max_length=max_tokens,
                return_tensors="pt"
            )
            
            # 토큰을 다시 텍스트로 변환
            truncated_text = self.inpaint_pipe.tokenizer.decode(
                truncated.input_ids[0],
                skip_special_tokens=True
            )
            
            logger.info(f"  - 잘린 프롬프트 토큰 수: {truncated.input_ids.shape[1]}")
            logger.info(f"  - 잘린 프롬프트 길이: {len(truncated_text)} 문자")
            
            return truncated_text.strip()
            
        except Exception as e:
            logger.warning(f"프롬프트 자르기 실패: {e}. 문자 수로 자릅니다.")
            # 오류 발생 시 간단히 문자 수로 자르기
            max_chars = int(max_tokens * 1.3)
            if len(prompt) > max_chars:
                return prompt[:max_chars].strip()
            return prompt
    
    def detect_faces(self, image: Image.Image) -> Tuple[Image.Image, int]:
        """
        MediaPipe를 사용하여 얼굴 감지 및 마스크 생성 (기존 호환성 유지)
        
        Args:
            image: 입력 이미지 (PIL Image)
        
        Returns:
            (mask_image, num_faces): 마스크 이미지 (얼굴=검정, 배경=흰색), 감지된 얼굴 수
        """
        mask, num_faces, _ = self.detect_faces_with_boxes(image)
        return mask, num_faces
        logger.info("=" * 80)
        logger.info("[단계 1] MediaPipe 얼굴 감지 시작")
        logger.info(f"  - 입력 이미지 크기: {image.size}")
        logger.info(f"  - 입력 이미지 모드: {image.mode}")
        
        start_time = time.time()
        
        if not MEDIAPIPE_AVAILABLE or self.face_detection is None:
            logger.warning("MediaPipe를 사용할 수 없습니다. 전체 이미지에 마스크를 적용합니다.")
            # 전체 이미지를 마스크로 사용 (얼굴=검정, 배경=흰색)
            # Inpainting에서는 배경을 변경하므로, 얼굴을 보호하려면 얼굴 영역을 검정으로
            mask = Image.new("RGB", image.size, (255, 255, 255))  # 전체 배경
            logger.info("  - 얼굴 감지 스킵: 전체 배경 마스크 생성")
            return mask, 0
        
        # RGB로 변환
        image_rgb = image.convert("RGB")
        
        # 얼굴 감지율 향상을 위해 이미지 크기 조정 (너무 크면 감지가 어려울 수 있음)
        # 원본 크기 저장
        original_size = image_rgb.size
        max_size = 1024
        image_for_detection = image_rgb
        
        # 이미지가 너무 크면 리사이즈 (최대 1024px)
        if max(original_size) > max_size:
            scale = max_size / max(original_size)
            new_size = (int(original_size[0] * scale), int(original_size[1] * scale))
            image_for_detection = image_rgb.resize(new_size, Image.LANCZOS)
            logger.info(f"  - 얼굴 감지를 위해 이미지 리사이즈: {original_size} -> {new_size}")
        
        image_np = np.array(image_for_detection)
        
        logger.info(f"  - 이미지 배열 shape: {image_np.shape}")
        
        # 얼굴 감지
        results = self.face_detection.process(image_np)
        
        detection_time = time.time() - start_time
        logger.info(f"  - 얼굴 감지 완료 ({detection_time:.3f}초)")
        
        # 마스크 생성 (배경=흰색, 얼굴=검정)
        # Inpainting에서는 흰색 영역이 변경되고, 검정 영역이 유지됨
        mask = Image.new("RGB", image.size, (255, 255, 255))  # 전체 배경을 흰색으로
        
        if results.detections:
            num_faces = len(results.detections)
            logger.info(f"  - 감지된 얼굴 수: {num_faces}개")
            
            draw = ImageDraw.Draw(mask)
            
            for idx, detection in enumerate(results.detections):
                # 바운딩 박스 추출
                bbox = detection.location_data.relative_bounding_box
                
                # 얼굴 감지에 사용한 이미지 크기에 맞춰 좌표 계산
                if max(original_size) > max_size:
                    # 리사이즈된 이미지에서의 좌표를 원본 크기로 변환
                    scale_factor = max(original_size) / max_size
                    x = int(bbox.xmin * image_for_detection.width * scale_factor)
                    y = int(bbox.ymin * image_for_detection.height * scale_factor)
                    w = int(bbox.width * image_for_detection.width * scale_factor)
                    h = int(bbox.height * image_for_detection.height * scale_factor)
                else:
                    x = int(bbox.xmin * image.width)
                    y = int(bbox.ymin * image.height)
                    w = int(bbox.width * image.width)
                    h = int(bbox.height * image.height)
                
                # 마스크 영역 확장 (얼굴 주변도 보호) - 패딩 최소화 (얼굴만 정확히 보호)
                padding = int(min(w, h) * 0.15)  # 25% → 15%로 감소 (얼굴 영역만 정확히 보호)
                x = max(0, x - padding)
                y = max(0, y - padding)
                w = min(image.width - x, w + padding * 2)
                h = min(image.height - y, h + padding * 2)
                
                # 얼굴 영역을 검정색으로 (유지 영역)
                draw.rectangle([x, y, x + w, y + h], fill=(0, 0, 0))
                
                logger.info(f"  - 얼굴 {idx+1}: 위치=({x}, {y}), 크기=({w}, {h}), 패딩={padding}")
        else:
            num_faces = 0
            logger.warning("  - 얼굴이 감지되지 않았습니다. 전체 배경에 스타일을 적용합니다.")
        
        mask_time = time.time() - start_time
        logger.info(f"[단계 1 완료] 얼굴 감지 및 마스크 생성 완료 (총 {mask_time:.3f}초)")
        logger.info("=" * 80)
        
        return mask, num_faces
    
    def apply_meitu_style(
        self,
        image: Image.Image,
        style: str,
        strength: float = 0.75,  # 배경 변경 강도 증가 (0.5 -> 0.75): 배경이 더 많이 변경되도록
        guidance_scale: float = 8.5,  # 가이던스 증가 (7.0 -> 8.5): 프롬프트를 더 강하게 따르도록
        num_inference_steps: int = 60,  # 스텝 수 증가 (50 -> 60): 더 정교한 생성
        progress_callback: Optional[Callable[[int, str, str], None]] = None
    ) -> Image.Image:
        """
        Meitu 스타일을 적용한 Inpainting
        
        Args:
            image: 입력 이미지
            style: Meitu 스타일 이름
            strength: 편집 강도 (0~1)
            guidance_scale: 프롬프트 추종도
            num_inference_steps: 추론 스텝 수
        
        Returns:
            보정된 이미지
        """
        logger.info("=" * 80)
        logger.info(f"[단계 2] Meitu 스타일 적용 시작 (스타일: {style})")
        
        if style not in MEITU_STYLES:
            logger.error(f"알 수 없는 스타일: {style}")
            raise ValueError(f"알 수 없는 스타일: {style}")
        
        if not DIFFUSERS_AVAILABLE:
            logger.error("Diffusers를 사용할 수 없습니다.")
            raise RuntimeError("Diffusers를 사용할 수 없습니다.")
        
        start_time = time.time()
        
        # 파이프라인 로드
        self._load_inpaint_pipeline()
        
        # 얼굴 감지 및 마스크 생성
        if progress_callback:
            progress_callback(20, "얼굴 감지", "MediaPipe로 얼굴을 감지하는 중...")
        mask, num_faces = self.detect_faces(image)
        
        logger.info(f"  - 감지된 얼굴 수: {num_faces}개")
        logger.info(f"  - 마스크 크기: {mask.size}")
        
        if progress_callback:
            if num_faces > 0:
                progress_callback(25, "얼굴 감지 완료", f"{num_faces}개의 얼굴이 감지되었습니다.")
            else:
                progress_callback(25, "얼굴 감지 완료", "얼굴이 감지되지 않아 전체 배경에 스타일을 적용합니다.")
        
        # 이미지 및 마스크 리사이즈 (비율 유지, 원본 크기 유지 또는 최대 1024px)
        original_size = image.size
        max_size = 1024  # 768 → 1024로 증가 (고품질 생성)
        
        # 원본 크기가 너무 크지 않으면 원본 크기 유지
        # 너무 크면 1024px로 제한 (메모리 절약)
        if max(original_size) <= max_size:
            target_size = original_size
            logger.info(f"  - 원본 크기 유지: {original_size}")
        else:
            ratio = max_size / max(original_size)
            target_size = (int(original_size[0] * ratio), int(original_size[1] * ratio))
            logger.info(f"  - 원본 크기: {original_size} -> 리사이즈: {target_size} (비율 유지, 최대 {max_size}px)")
        
        if progress_callback:
            progress_callback(30, "이미지 준비", "Inpainting을 위해 이미지를 준비하는 중...")
        
        # 고품질 리사이즈 (LANCZOS는 최고 품질 보간 방법)
        image_resized = image.resize(target_size, Image.LANCZOS)
        mask_resized = mask.resize(target_size, Image.LANCZOS)
        
        # 프롬프트 생성 및 토큰 길이 확인
        # 배경만 보정되도록 강조, 얼굴은 절대 건드리지 않도록 (간결하게)
        base_prompt = MEITU_STYLES[style]
        prompt = f"{base_prompt}, background only, do not modify face, keep face unchanged, high quality"
        
        # Negative prompt 강화: 얼굴 보존, 배경 일그러짐 방지, 기괴한 결과 방지
        negative_prompt = (
            "face, person, human, portrait, face change, face modification, face alteration, "
            "face distortion, face blur, face deformation, face mutation, face swap, "
            "blurred face, smudged face, face artifacts, face quality loss, "
            "weird face, strange face, uncanny valley, horror, nightmare, "
            "bad anatomy, deformed, disfigured, mutated, extra limbs, missing limbs, malformed, "
            "blurry, low quality, distorted, ugly, background distortion, background warping, "
            "background artifacts, background blur, background noise, background compression, "
            "artifacts, jpeg artifacts, compression artifacts, pixelated, "
            "oversaturated, oversharpened, unnatural colors, cartoonish, "
            "geometric distortion, perspective distortion, background stretching"
        )
        
        # 프롬프트 토큰 길이 확인 및 자동 자르기 (70토큰 이내로 제한)
        prompt = self._truncate_prompt(prompt, max_tokens=70)
        
        logger.info(f"  - 프롬프트 길이: {len(prompt)} 문자")
        logger.info(f"  - 파라미터: strength={strength}, guidance_scale={guidance_scale}, steps={num_inference_steps}")
        
        # Inpainting 실행
        logger.info("  - Inpainting 추론 시작...")
        inference_start = time.time()
        
        # 메모리 확인 (GPU 사용 시)
        if torch.cuda.is_available():
            try:
                memory_allocated = torch.cuda.memory_allocated() / 1024**3  # GB
                memory_reserved = torch.cuda.memory_reserved() / 1024**3  # GB
                logger.info(f"  - GPU 메모리 상태: 할당={memory_allocated:.2f}GB, 예약={memory_reserved:.2f}GB")
            except Exception as e:
                logger.warning(f"GPU 메모리 확인 실패: {e}")
        
        # Inpainting 시작 전 진행률 업데이트
        if progress_callback:
            progress_callback(30, "Inpainting 시작", "스타일 적용을 시작합니다...")
        
        # diffusers 최신 버전에 맞는 콜백 형식 사용
        # callback_steps는 deprecated 되었으므로 제거
        callback_worked = False
        result = None
        
        try:
            # 최신 diffusers 형식: callback_on_step_end 사용 (callback_steps 제거)
            def on_step_end(pipe, step_index, timestep, callback_kwargs):
                try:
                    if progress_callback:
                        # Inpainting 진행률: 30% ~ 60% (스텝 수에 따라 동적 계산)
                        # step_index는 0부터 시작하므로 +1 해서 표시
                        step_progress = 30 + int(((step_index + 1) / num_inference_steps) * 30)
                        # 최대 60%로 제한 (나머지는 PhotoGuard에서)
                        step_progress = min(step_progress, 60)
                        progress_callback(
                            step_progress,
                            "Inpainting 진행 중",
                            f"스타일 적용 중... ({step_index + 1}/{num_inference_steps} 스텝)"
                        )
                        # 로그는 10스텝마다만 출력 (너무 많은 로그 방지)
                        if (step_index + 1) % 10 == 0 or step_index == 0:
                            logger.info(f"  - Inpainting 진행률: {step_progress}% ({step_index + 1}/{num_inference_steps} 스텝)")
                except Exception as e:
                    logger.warning(f"Inpainting 진행률 콜백 오류: {e}")
                return callback_kwargs
            
            # 최신 diffusers 버전: callback_on_step_end만 사용 (callback_steps 제거)
            try:
                logger.info("  - Inpainting 파이프라인 호출 시작...")
                result = self.inpaint_pipe(
                    prompt=prompt,
                    negative_prompt=negative_prompt,
                    image=image_resized,
                    mask_image=mask_resized,
                    strength=strength,
                    guidance_scale=guidance_scale,
                    num_inference_steps=num_inference_steps,
                    callback_on_step_end=on_step_end,
                    # callback_steps 제거 (deprecated)
                    prompt_embeds=None,
                    negative_prompt_embeds=None
                )
                callback_worked = True
                logger.info("  - Inpainting 콜백이 정상적으로 작동했습니다.")
            except (TypeError, AttributeError) as e:
                # 구버전 diffusers는 callback 형식이 다를 수 있음
                logger.warning(f"callback_on_step_end가 지원되지 않습니다: {e}. 콜백 없이 진행합니다.")
                # 진행률을 중간값으로 업데이트
                if progress_callback:
                    progress_callback(45, "Inpainting 진행 중", "스타일 적용 중... (진행률 정보 없음)")
                logger.info("  - Inpainting 파이프라인 호출 시작 (콜백 없이)...")
                result = self.inpaint_pipe(
                    prompt=prompt,
                    negative_prompt=negative_prompt,
                    image=image_resized,
                    mask_image=mask_resized,
                    strength=strength,
                    guidance_scale=guidance_scale,
                    num_inference_steps=num_inference_steps
                )
        except RuntimeError as e:
            # 메모리 부족 등 런타임 오류
            error_str = str(e).lower()
            logger.error(f"Inpainting RuntimeError 발생: {e}")
            logger.error(f"오류 타입: {type(e).__name__}")
            if "out of memory" in error_str or "cuda" in error_str:
                logger.error("GPU 메모리 부족으로 인한 오류입니다.")
                if torch.cuda.is_available():
                    torch.cuda.empty_cache()
                    logger.info("  - GPU 메모리 캐시 정리 완료")
                raise RuntimeError(f"메모리 부족: {e}")
            else:
                raise
        except Exception as e:
            # 프롬프트 관련 오류인지 확인
            error_str = str(e).lower()
            logger.error(f"Inpainting 실행 중 예외 발생: {e}")
            logger.error(f"오류 타입: {type(e).__name__}")
            logger.error(f"오류 상세:", exc_info=True)
            
            if "token" in error_str or "sequence length" in error_str:
                logger.error(f"프롬프트 토큰 오류: {e}")
                logger.error("프롬프트를 더 짧게 자르고 재시도합니다...")
                # 더 짧게 자르기 (70 토큰으로)
                prompt = self._truncate_prompt(MEITU_STYLES[style], max_tokens=70)
                logger.info(f"재시도 프롬프트 길이: {len(prompt)} 문자")
                # 재시도 (콜백 없이)
                if progress_callback:
                    progress_callback(40, "Inpainting 재시도", "프롬프트를 조정하고 재시도 중...")
                try:
                    result = self.inpaint_pipe(
                        prompt=prompt,
                        negative_prompt=negative_prompt,
                        image=image_resized,
                        mask_image=mask_resized,
                        strength=strength,
                        guidance_scale=guidance_scale,
                        num_inference_steps=num_inference_steps
                    )
                except Exception as retry_error:
                    logger.error(f"Inpainting 재시도 실패: {retry_error}", exc_info=True)
                    raise RuntimeError(f"Inpainting 실행 실패: {retry_error}")
            else:
                # 메모리 정리 시도
                if torch.cuda.is_available():
                    try:
                        torch.cuda.empty_cache()
                        logger.info("  - GPU 메모리 캐시 정리 완료 (오류 후)")
                    except Exception as cache_error:
                        logger.warning(f"메모리 정리 실패: {cache_error}")
                raise RuntimeError(f"Inpainting 실행 실패: {e}")
        
        # 결과 확인
        if result is None:
            raise RuntimeError("Inpainting 결과가 None입니다. 추론이 실패했을 수 있습니다.")
        
        # 콜백이 작동하지 않은 경우를 대비한 안전장치
        # (콜백이 호출되지 않았지만 TypeError가 발생하지 않은 경우)
        if not callback_worked and progress_callback:
            # Inpainting이 완료되었으므로 진행률을 60%로 업데이트
            logger.info("  - Inpainting 완료 (콜백 정보 없음)")
            progress_callback(60, "Inpainting 완료", "스타일 적용이 완료되었습니다.")
        
        inference_time = time.time() - inference_start
        logger.info(f"  - Inpainting 추론 완료 ({inference_time:.2f}초)")
        
        if progress_callback:
            progress_callback(60, "Inpainting 완료", "스타일 적용이 완료되었습니다.")
        
        # 결과 이미지 추출
        try:
            styled_image = result.images[0]
        except (AttributeError, IndexError) as e:
            logger.error(f"결과 이미지 추출 실패: {e}")
            logger.error(f"결과 타입: {type(result)}")
            raise RuntimeError(f"Inpainting 결과에서 이미지를 추출할 수 없습니다: {e}")
        
        # 메모리 정리 (GPU 메모리 해제)
        if torch.cuda.is_available():
            torch.cuda.empty_cache()
            logger.info("  - GPU 메모리 정리 완료")
        
        # 얼굴 영역 보존을 위한 블렌딩 (원본 얼굴과 결과 이미지 블렌딩)
        if num_faces > 0:
            logger.info("  - 얼굴 영역 보존을 위한 블렌딩 시작...")
            
            # 크기 확인 및 일치시키기
            styled_size = styled_image.size
            logger.info(f"  - styled_image 크기: {styled_size}")
            logger.info(f"  - target_size: {target_size}")
            logger.info(f"  - mask_resized 크기: {mask_resized.size}")
            
            # 원본 이미지를 styled_image 크기로 리사이즈
            original_resized = image.resize(styled_size, Image.LANCZOS)
            # 마스크도 styled_image 크기로 리사이즈
            mask_resized_for_blend = mask_resized.resize(styled_size, Image.LANCZOS)
            
            # 마스크를 사용하여 얼굴 영역만 원본으로 복원
            styled_array = np.array(styled_image)
            original_array = np.array(original_resized)
            mask_array = np.array(mask_resized_for_blend.convert("L")) / 255.0
            
            # 크기 일치 확인
            if styled_array.shape[:2] != original_array.shape[:2] or styled_array.shape[:2] != mask_array.shape:
                logger.error(f"  - 크기 불일치 오류:")
                logger.error(f"    styled_array: {styled_array.shape}")
                logger.error(f"    original_array: {original_array.shape}")
                logger.error(f"    mask_array: {mask_array.shape}")
                # 크기를 강제로 맞춤
                min_h = min(styled_array.shape[0], original_array.shape[0], mask_array.shape[0])
                min_w = min(styled_array.shape[1], original_array.shape[1], mask_array.shape[1])
                styled_array = styled_array[:min_h, :min_w, :]
                original_array = original_array[:min_h, :min_w, :]
                mask_array = mask_array[:min_h, :min_w]
                logger.warning(f"  - 크기를 강제로 맞춤: ({min_h}, {min_w})")
            
            # 얼굴 영역(검정색)은 원본을 보존 (95% 원본, 5% 스타일 적용)
            # 배경 영역(흰색)은 스타일 적용 결과 사용
            # 마스크가 0(검정=얼굴)일수록 원본을 더 많이 사용
            face_mask = 1.0 - mask_array  # 얼굴 영역은 1.0, 배경은 0.0
            face_mask = np.clip(face_mask * 0.95, 0, 1)  # 얼굴 영역 95% 보존 (배경은 더 많이 변경되도록)
            
            # RGB 채널별로 블렌딩
            for c in range(3):
                styled_array[:, :, c] = (
                    original_array[:, :, c] * face_mask +
                    styled_array[:, :, c] * (1 - face_mask)
                ).astype(np.uint8)
            
            styled_image = Image.fromarray(styled_array)
            logger.info("  - 얼굴 영역 블렌딩 완료")
        
        # 원본 크기로 리사이즈 (필요한 경우만)
        if styled_image.size != original_size:
            logger.info(f"  - 결과 리사이즈: {styled_image.size} -> {original_size} (고품질 보간)")
            # 고품질 보간으로 원본 크기 복원
            styled_image = styled_image.resize(original_size, Image.LANCZOS)
        else:
            logger.info(f"  - 원본 크기 유지: {styled_image.size}")
        
        # 후처리: 이미지 품질 향상
        styled_image = self._enhance_image_quality(styled_image)
        
        # 레트로 퓨쳐리즘 스타일인 경우 블루 오버레이 및 대비 조정 적용
        if style == "레트로 퓨쳐리즘":
            logger.info("  - 레트로 퓨쳐리즘 스타일 감지: 블루 오버레이 및 대비 조정 적용")
            styled_image = self._apply_retro_futurism_overlay(styled_image)
        
        total_time = time.time() - start_time
        logger.info(f"[단계 2 완료] Meitu 스타일 적용 완료 (총 {total_time:.2f}초)")
        logger.info("=" * 80)
        
        return styled_image
    
    def process_meitu_protect(
        self,
        image: Image.Image,
        style: str,
        protect: bool = True,
        protection_budget: float = 0.05,  # 노이즈 강도 낮춤 (0.07 → 0.05)
        progress_callback: Optional[Callable[[int, str, str], None]] = None
    ) -> Tuple[Image.Image, Dict]:
        """
        전체 파이프라인: Meitu 보정 + PhotoGuard 보호
        
        Args:
            image: 입력 이미지
            style: Meitu 스타일 이름
            protect: PhotoGuard 보호 적용 여부
            protection_budget: PhotoGuard 노이즈 레벨 (0~1)
        
        Returns:
            (processed_image, metadata): 처리된 이미지 및 메타데이터
        """
        logger.info("=" * 80)
        logger.info("=" * 80)
        logger.info("🎨 Meitu + PhotoGuard 파이프라인 시작")
        logger.info(f"  - 스타일: {style}")
        logger.info(f"  - 보호 적용: {protect}")
        logger.info(f"  - 보호 강도: {protection_budget}")
        logger.info("=" * 80)
        
        pipeline_start = time.time()
        metadata = {
            "style": style,
            "protect": protect,
            "protection_budget": protection_budget,
            "processing_steps": []
        }
        
        # 1단계: Meitu 스타일 적용
        logger.info("")
        logger.info(">>> [1단계] Meitu 스타일 보정 시작")
        if progress_callback:
            progress_callback(20, "얼굴 감지", "MediaPipe로 얼굴을 감지하는 중...")
        step1_start = time.time()
        
        styled_image = self.apply_meitu_style(image, style, progress_callback=progress_callback)
        
        step1_time = time.time() - step1_start
        metadata["processing_steps"].append({
            "step": "meitu_style",
            "time": f"{step1_time:.2f}s"
        })
        logger.info(f">>> [1단계 완료] Meitu 스타일 보정 완료 ({step1_time:.2f}초)")
        
        if progress_callback:
            progress_callback(60, "Meitu 스타일 적용 완료", "스타일 보정이 완료되었습니다.")
        
        # 2단계: PhotoGuard 보호 (선택사항)
        final_image = styled_image
        
        if protect:
            logger.info("")
            logger.info(">>> [2단계] PhotoGuard 보호 시작")
            if progress_callback:
                progress_callback(65, "PhotoGuard 보호", "이미지 보호 처리 중...")
            step2_start = time.time()
            
            try:
                from photoguard_api import protect_image_simple
                
                logger.info(f"  - PhotoGuard budget: {protection_budget}")
                
                # PhotoGuard 보호 진행률 콜백 함수 생성
                def photoguard_progress_callback(progress: int, stage: str, message: str = ""):
                    if progress_callback:
                        progress_callback(progress, stage, message)
                
                protected_image = protect_image_simple(
                    styled_image,
                    perturbation_budget=protection_budget,
                    num_iterations=5,  # 반복 횟수 5번으로 고정
                    progress_callback=photoguard_progress_callback,
                    progress_start=65,
                    progress_end=85
                )
                final_image = protected_image
                
                if progress_callback:
                    progress_callback(85, "PhotoGuard 보호 완료", "보호 처리가 완료되었습니다.")
                
                step2_time = time.time() - step2_start
                metadata["processing_steps"].append({
                    "step": "photoguard_protection",
                    "time": f"{step2_time:.2f}s"
                })
                logger.info(f">>> [2단계 완료] PhotoGuard 보호 완료 ({step2_time:.2f}초)")
                
            except Exception as e:
                logger.error(f"PhotoGuard 보호 실패: {e}")
                logger.warning("보정된 이미지만 반환합니다.")
                metadata["protection_error"] = str(e)
        
        # 최종 메타데이터
        total_time = time.time() - pipeline_start
        metadata["total_time"] = f"{total_time:.2f}s"
        metadata["original_size"] = f"{image.size[0]}x{image.size[1]}"
        metadata["final_size"] = f"{final_image.size[0]}x{final_image.size[1]}"
        
        logger.info("")
        logger.info("=" * 80)
        logger.info("✅ 파이프라인 완료!")
        logger.info(f"  - 총 처리 시간: {total_time:.2f}초")
        logger.info(f"  - 원본 크기: {metadata['original_size']}")
        logger.info(f"  - 최종 크기: {metadata['final_size']}")
        logger.info("=" * 80)
        logger.info("=" * 80)
        
        return final_image, metadata

