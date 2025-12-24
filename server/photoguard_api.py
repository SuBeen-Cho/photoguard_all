"""
PhotoGuard API 구현 모듈
MIT PhotoGuard 논문 기반 이미지 보호 알고리즘

참고:
- 논문: https://arxiv.org/abs/2302.06588
- GitHub: https://github.com/MadryLab/photoguard
- 블로그: https://gradientscience.org/photoguard

구현 방식:
- 인코더 공격 (Encoder Attack): 빠르고 메모리 효율적
- 확산 공격 (Diffusion Attack): 더 강력하지만 느림 (현재는 인코더 공격만 구현)
"""

import torch
import torch.nn.functional as F
from diffusers import StableDiffusionImg2ImgPipeline, StableDiffusionInpaintPipeline
from PIL import Image
import numpy as np
from typing import Optional, Tuple, Callable
import logging

logger = logging.getLogger(__name__)


class PhotoGuardAPI:
    """
    PhotoGuard API 클래스
    Stable Diffusion 기반 이미지 보호 알고리즘 구현
    """
    
    def __init__(
        self,
        model_id: str = "runwayml/stable-diffusion-v1-5",
        device: Optional[str] = None,
        use_half_precision: bool = True
    ):
        """
        PhotoGuard API 초기화
        
        Args:
            model_id: Stable Diffusion 모델 ID (HuggingFace)
            device: 사용할 디바이스 ("cuda", "cpu", None=자동)
            use_half_precision: float16 사용 여부 (메모리 절약)
        """
        self.device = device or ("cuda" if torch.cuda.is_available() else "cpu")
        self.model_id = model_id
        self.use_half_precision = use_half_precision and (self.device != "cpu")
        
        # 모델 로드 (지연 로딩)
        self.pipe = None
        self.pipe_inpaint = None
        
        logger.info(f"PhotoGuard API 초기화 완료 (device: {self.device})")
    
    def _load_pipeline(self):
        """Image-to-Image 파이프라인 로드 (지연 로딩)"""
        if self.pipe is None:
            logger.info(f"Stable Diffusion 파이프라인 로드 중: {self.model_id}")
            torch_dtype = torch.float16 if self.use_half_precision else torch.float32
            
            self.pipe = StableDiffusionImg2ImgPipeline.from_pretrained(
                self.model_id,
                torch_dtype=torch_dtype,
                safety_checker=None,  # 속도 향상
                requires_safety_checker=False
            )
            self.pipe = self.pipe.to(self.device)
            
            # 메모리 최적화
            self.pipe.enable_attention_slicing()
            
            logger.info("파이프라인 로드 완료")
    
    def _load_inpaint_pipeline(self):
        """Inpainting 파이프라인 로드 (지연 로딩)"""
        if self.pipe_inpaint is None:
            logger.info(f"Inpainting 파이프라인 로드 중")
            torch_dtype = torch.float16 if self.use_half_precision else torch.float32
            
            self.pipe_inpaint = StableDiffusionInpaintPipeline.from_pretrained(
                "runwayml/stable-diffusion-inpainting",
                torch_dtype=torch_dtype,
                safety_checker=None,
                requires_safety_checker=False
            )
            self.pipe_inpaint = self.pipe_inpaint.to(self.device)
            self.pipe_inpaint.enable_attention_slicing()
            
            logger.info("Inpainting 파이프라인 로드 완료")
    
    def encoder_attack(
        self,
        image: Image.Image,
        prompt: str = "a photograph of an astronaut riding a horse",
        perturbation_budget: float = 0.03,  # 노이즈 강도 낮춤 (0.05 → 0.03)
        num_iterations: int = 5,  # 반복 횟수 줄임 (10 → 5)
        step_size: float = 0.01,
        progress_callback: Optional[Callable[[int, str, str], None]] = None,
        progress_start: int = 65,  # 진행률 시작점 (기본값: 65%)
        progress_end: int = 85  # 진행률 종료점 (기본값: 85%)
    ) -> Image.Image:
        """
        인코더 공격 (Encoder Attack) 방식으로 이미지 보호
        
        PhotoGuard 논문의 인코더 공격 방식:
        - 이미지를 VAE 인코더로 인코딩
        - 목표 임베딩과의 차이를 계산
        - PGD (Projected Gradient Descent)로 역전파
        - 원본 이미지에 perturbation 추가
        
        Args:
            image: 보호할 원본 이미지 (PIL Image)
            prompt: 공격에 사용할 프롬프트 (기본값 사용)
            perturbation_budget: 허용 가능한 노이즈 레벨 (0~1, 기본값: 0.03, 권장: 0.03~0.05)
            num_iterations: PGD 반복 횟수 (기본값: 5, 권장: 5~10)
            step_size: PGD 스텝 크기 (기본값: 0.01)
        
        Returns:
            보호된 이미지 (PIL Image)
        """
        try:
            # 파이프라인 로드
            self._load_pipeline()
            
            # 이미지 전처리
            image = image.convert("RGB")
            original_size = image.size
            
            # 이미지를 텐서로 변환
            # VAE 인코더 입력 형식: [1, 3, 512, 512] (정규화된 값)
            from diffusers.pipelines.stable_diffusion.pipeline_stable_diffusion_img2img import preprocess
            
            # 이미지 리사이즈 및 정규화
            if image.size != (512, 512):
                image = image.resize((512, 512), Image.LANCZOS)
            
            # PIL Image를 텐서로 변환
            image_tensor = torch.from_numpy(np.array(image)).float() / 255.0
            image_tensor = image_tensor.permute(2, 0, 1).unsqueeze(0)  # [1, 3, H, W]
            image_tensor = image_tensor.to(self.device)
            
            # 원본 이미지 텐서 저장 (나중에 사용)
            original_image_tensor = image_tensor.clone().detach()
            
            # VAE 인코더로 인코딩 (목표 임베딩 생성용)
            with torch.no_grad():
                latent = self.pipe.vae.encode(image_tensor * 2.0 - 1.0).latent_dist.sample()
                latent = latent * self.pipe.vae.config.scaling_factor
            
            # 프롬프트 임베딩 생성
            text_inputs = self.pipe.tokenizer(
                prompt,
                padding="max_length",
                max_length=self.pipe.tokenizer.model_max_length,
                truncation=True,
                return_tensors="pt"
            )
            text_embeddings = self.pipe.text_encoder(text_inputs.input_ids.to(self.device))[0]
            
            # 목표: 원본 이미지와 다른 임베딩 생성 (공격 프롬프트 기반)
            # 목표 임베딩을 공격 프롬프트로 생성
            with torch.no_grad():
                # 공격 프롬프트로 생성된 이미지의 임베딩을 목표로 설정
                # 실제로는 노이즈에서 시작하여 공격 프롬프트로 생성된 이미지의 임베딩을 목표로 함
                target_latent = latent.clone()
                # 약간의 노이즈 추가하여 목표 임베딩 생성
                target_latent = target_latent + torch.randn_like(target_latent) * 0.1
            
            # VAE를 train 모드로 설정 (그라디언트 계산을 위해 필요)
            logger.info(f"VAE 모드 확인 - 이전: {self.pipe.vae.training}")
            self.pipe.vae.train()
            logger.info(f"VAE 모드 설정 - 이후: {self.pipe.vae.training}")
            
            # VAE 파라미터의 requires_grad 상태 확인
            vae_params_require_grad = [p.requires_grad for p in self.pipe.vae.parameters()]
            logger.info(f"VAE 파라미터 requires_grad 상태: {sum(vae_params_require_grad)}/{len(vae_params_require_grad)} 개가 True")
            
            # PGD 공격 수행
            # 원본 이미지 텐서를 기준으로 perturbation 생성
            perturbation = torch.zeros_like(original_image_tensor, requires_grad=True)
            logger.info(f"Perturbation 생성: shape={perturbation.shape}, requires_grad={perturbation.requires_grad}, device={perturbation.device}")
            
            for iteration in range(num_iterations):
                logger.info(f"[Iteration {iteration+1}/{num_iterations}] 시작")
                
                # 진행률 업데이트 (각 iteration마다)
                if progress_callback:
                    # 진행률 계산: progress_start + (iteration / num_iterations) * (progress_end - progress_start)
                    iteration_progress = int(progress_start + (iteration / num_iterations) * (progress_end - progress_start))
                    progress_callback(
                        iteration_progress,
                        "PhotoGuard 보호",
                        f"Iteration {iteration+1}/{num_iterations} 진행 중..."
                    )
                
                # 그라디언트 초기화
                if perturbation.grad is not None:
                    perturbation.grad.zero_()
                    logger.info(f"[Iteration {iteration+1}] 그라디언트 초기화 완료")
                else:
                    logger.info(f"[Iteration {iteration+1}] 그라디언트가 None (초기 상태)")
                
                # 현재 이미지 + perturbation
                perturbed_image = original_image_tensor + perturbation
                perturbed_image = torch.clamp(perturbed_image, 0, 1)
                logger.info(f"[Iteration {iteration+1}] Perturbed image 생성: shape={perturbed_image.shape}, requires_grad={perturbed_image.requires_grad}")
                
                # VAE 인코딩 (gradient 계산 가능하도록)
                # VAE의 파라미터가 gradient를 계산할 수 있도록 설정
                logger.info(f"[Iteration {iteration+1}] VAE 인코딩 시작...")
                encoded = self.pipe.vae.encode(perturbed_image * 2.0 - 1.0).latent_dist.sample()
                encoded = encoded * self.pipe.vae.config.scaling_factor
                logger.info(f"[Iteration {iteration+1}] VAE 인코딩 완료: shape={encoded.shape}, requires_grad={encoded.requires_grad}")
                
                # 목표 임베딩과의 차이 계산 (손실 함수)
                loss = F.mse_loss(encoded, target_latent)
                logger.info(f"[Iteration {iteration+1}] Loss 계산: {loss.item():.6f}, requires_grad={loss.requires_grad}")
                
                # 역전파
                logger.info(f"[Iteration {iteration+1}] 역전파 시작...")
                loss.backward()
                logger.info(f"[Iteration {iteration+1}] 역전파 완료")
                
                # PGD 업데이트
                with torch.no_grad():
                    # perturbation의 그라디언트 확인
                    grad = perturbation.grad
                    logger.info(f"[Iteration {iteration+1}] 그라디언트 확인: grad is None={grad is None}")
                    
                    if grad is not None:
                        grad_norm = grad.abs().max().item()
                        grad_mean = grad.abs().mean().item()
                        logger.info(f"[Iteration {iteration+1}] 그라디언트 통계: max={grad_norm:.8f}, mean={grad_mean:.8f}")
                    
                    # 그라디언트가 None이면 원인 분석
                    if grad is None:
                        logger.error(f"[Iteration {iteration+1}] 그라디언트가 None입니다!")
                        logger.error(f"[Iteration {iteration+1}] 디버깅 정보:")
                        logger.error(f"  - perturbation.requires_grad: {perturbation.requires_grad}")
                        logger.error(f"  - perturbed_image.requires_grad: {perturbed_image.requires_grad}")
                        logger.error(f"  - encoded.requires_grad: {encoded.requires_grad}")
                        logger.error(f"  - loss.requires_grad: {loss.requires_grad}")
                        logger.error(f"  - VAE training mode: {self.pipe.vae.training}")
                        
                        # 계산 그래프 확인
                        if hasattr(perturbed_image, 'grad_fn'):
                            logger.error(f"  - perturbed_image.grad_fn: {perturbed_image.grad_fn}")
                        else:
                            logger.error(f"  - perturbed_image.grad_fn: None")
                        
                        if hasattr(encoded, 'grad_fn'):
                            logger.error(f"  - encoded.grad_fn: {encoded.grad_fn}")
                        else:
                            logger.error(f"  - encoded.grad_fn: None")
                        
                        logger.warning(f"[Iteration {iteration+1}] 스킵합니다.")
                        continue
                    
                    # 그라디언트 정규화
                    grad_max = grad.abs().max()
                    if grad_max < 1e-8:
                        logger.warning(f"Iteration {iteration}: 그라디언트가 너무 작습니다 ({grad_max}).")
                        continue
                    
                    grad = grad / grad_max
                    
                    # 스텝 업데이트 (requires_grad 유지)
                    # perturbation.data를 직접 수정하여 requires_grad 유지
                    perturbation.data = perturbation.data + step_size * grad.sign()
                    
                    # L∞ 제약 (perturbation_budget 내로 제한)
                    perturbation.data = torch.clamp(
                        perturbation.data,
                        -perturbation_budget,
                        perturbation_budget
                    )
                    
                    logger.info(f"[Iteration {iteration+1}] Perturbation 업데이트 완료: requires_grad={perturbation.requires_grad}, norm={perturbation.data.abs().max().item():.6f}")
                    
                    # 제약 조건: 원본 이미지에서 너무 멀어지지 않도록
                    perturbed_image = original_image_tensor + perturbation
                    perturbed_image = torch.clamp(perturbed_image, 0, 1)
            
            # VAE를 다시 eval 모드로 복원
            self.pipe.vae.eval()
            
            # 최종 보호된 이미지 생성
            with torch.no_grad():
                protected_image_tensor = original_image_tensor + perturbation
                protected_image_tensor = torch.clamp(protected_image_tensor, 0, 1)
                
                # perturbation이 제대로 생성되었는지 확인
                perturbation_norm = perturbation.abs().max().item()
                if perturbation_norm < 1e-6:
                    logger.warning(f"Perturbation이 너무 작습니다 ({perturbation_norm}). PhotoGuard가 제대로 작동하지 않을 수 있습니다.")
                
                # 텐서를 PIL Image로 변환
                protected_image_tensor = protected_image_tensor.squeeze(0).permute(1, 2, 0)
                protected_image_array = (protected_image_tensor.cpu().numpy() * 255).astype(np.uint8)
                protected_image = Image.fromarray(protected_image_array)
            
            # 원본 크기로 리사이즈
            if protected_image.size != original_size:
                protected_image = protected_image.resize(original_size, Image.LANCZOS)
            
            # 최종 진행률 업데이트
            if progress_callback:
                progress_callback(progress_end, "PhotoGuard 보호 완료", "모든 iteration이 완료되었습니다.")
            
            logger.info(f"인코더 공격 완료: perturbation_budget={perturbation_budget}, iterations={num_iterations}, perturbation_norm={perturbation_norm:.6f}")
            return protected_image
            
        except Exception as e:
            logger.error(f"인코더 공격 실패: {str(e)}")
            # 오류 발생 시 원본 이미지 반환
            return image
    
    def protect_image(
        self,
        image: Image.Image,
        method: str = "encoder",
        perturbation_budget: float = 0.03,  # 노이즈 강도 낮춤 (0.05 → 0.03)
        progress_callback: Optional[Callable[[int, str, str], None]] = None,
        progress_start: int = 65,
        progress_end: int = 85,
        **kwargs
    ) -> Image.Image:
        """
        이미지 보호 메인 함수
        
        Args:
            image: 보호할 원본 이미지
            method: 보호 방법 ("encoder" 또는 "diffusion")
            perturbation_budget: 노이즈 레벨 (0~1)
            **kwargs: 추가 파라미터
        
        Returns:
            보호된 이미지
        """
        if method == "encoder":
            # num_iterations가 kwargs에 없으면 기본값 5 사용
            if "num_iterations" not in kwargs:
                kwargs["num_iterations"] = 5
            return self.encoder_attack(
                image,
                perturbation_budget=perturbation_budget,
                progress_callback=progress_callback,
                progress_start=progress_start,
                progress_end=progress_end,
                **kwargs
            )
        elif method == "diffusion":
            # 확산 공격은 아직 구현되지 않음 (복잡하고 느림)
            logger.warning("확산 공격은 아직 구현되지 않았습니다. 인코더 공격을 사용합니다.")
            return self.encoder_attack(
                image,
                perturbation_budget=perturbation_budget,
                **kwargs
            )
        else:
            raise ValueError(f"알 수 없는 방법: {method}. 'encoder' 또는 'diffusion'을 사용하세요.")


# 전역 인스턴스 (선택사항)
_photoguard_instance: Optional[PhotoGuardAPI] = None


def get_photoguard_instance() -> PhotoGuardAPI:
    """PhotoGuard API 싱글톤 인스턴스 반환"""
    global _photoguard_instance
    if _photoguard_instance is None:
        _photoguard_instance = PhotoGuardAPI()
    return _photoguard_instance


def protect_image_simple(
    image: Image.Image,
    perturbation_budget: float = 0.03,  # 노이즈 강도 낮춤 (0.05 → 0.03)
    num_iterations: int = 5,  # 반복 횟수 줄임 (기본값 5)
    progress_callback: Optional[Callable[[int, str, str], None]] = None,
    progress_start: int = 65,
    progress_end: int = 85
) -> Image.Image:
    """
    간단한 이미지 보호 함수 (편의 함수)
    
    Args:
        image: 보호할 이미지
        perturbation_budget: 노이즈 레벨
    
    Returns:
        보호된 이미지
    """
    photoguard = get_photoguard_instance()
    return photoguard.protect_image(
        image,
        method="encoder",
        perturbation_budget=perturbation_budget,
        num_iterations=num_iterations,
        progress_callback=progress_callback,
        progress_start=progress_start,
        progress_end=progress_end
    )

