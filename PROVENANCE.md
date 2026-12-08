# 자료 출처

## 앱과 모델

- Android 연동본: TTV-OrangePi-20261125/TTV의 코드와 리소스
- GGUF: 제공된 Q8_0, Q4_K_M, Q5_K_M, F16 파일
- 이전 LoRA: 2026-10-11 제공 ZIP의 어댑터, 토크나이저, 설정, training_args.bin

## 평가자료

- 제공된 gguf_quant_comparison.csv, gguf_benchmark_settings.csv, gguf_outputs_side_by_side.csv, eval_prompts.jsonl
- 2026-11-25 Orange Pi의 원본 요청, 응답, 서버 설정, 측정 스크립트
- 기존 Windows Q8_0 시험 결과와 별도 제공 ttv_test_results_v1.csv

## 외부 소스와 배포 도구

- llama.cpp: 실제 서버와 첨부 평가 설정에 기록된 버전의 공식 원본 소스
- scripts/download_models.py: 모델 패키지 다운로드, SHA-256 검증, F16 분할 파일 복원
- server/build_and_run.sh: 포함된 소스의 빌드와 서버 실행 보조
- scripts/benchmark.py: 앱 프롬프트를 사용하는 HTTP 측정 보조

모델은 GitHub Release에, 앱 코드와 평가자료는 저장소에 보관합니다. 원본 파일명과 평가 결과를 유지하며 외부 소스와 모델의 라이선스를 함께 제공합니다.
