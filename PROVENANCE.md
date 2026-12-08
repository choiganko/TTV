# 전체 자료의 출처와 확보 범위

## 제공받은 원본

- Android 연동본: TTV-OrangePi-20261125/TTV의 코드와 리소스
- 최종 GGUF: 2026-11-16 제공 묶음의 Q8_0, Q4_K_M, Q5_K_M 및 별도 F16
- 평가: gguf_quant_comparison.csv, gguf_benchmark_settings.csv, gguf_outputs_side_by_side.csv, eval_prompts.jsonl
- 이전 LoRA: 2026-10-11 제공 ZIP의 어댑터·토크나이저·설정·training_args.bin
- 실측: 2026-11-25 Orange Pi의 원본 요청·응답·설정·측정 스크립트, Windows Q8_0 결과

이전 LoRA 설정에서 기본 모델 Llama-3.2-1B-Instruct를 확인했습니다. 10월 어댑터와 11월 최종 Sonnet GGUF의 직접 계보는 확인되지 않았습니다. training_args.bin은 제공된 직렬화 파일 그대로 보존했으며 실행·역직렬화하지 않았습니다.

## 공식 upstream 소스

검증 서버와 첨부 평가 설정에 기록된 커밋을 각각 공식 ggml-org/llama.cpp에서 내려받았습니다. 전체 소스·라이선스·SHA-256을 third_party에 포함했습니다.

## 이번 정리에서 추가한 도구

- 모델 ZIP 다운로드·검증·F16 복원: scripts/download_models.py
- 소스 빌드·서버 실행: server/build_and_run.sh
- 제공 F16 재양자화: scripts/quantize_existing_f16.sh
- 동일 5개 입력의 휴대용 측정: scripts/benchmark.py

이 도구들은 과거 실험의 원본 실행 코드라고 주장하지 않습니다. 기존 GGUF의 바이트 단위 재생성·전체 재학습을 보장하지 않습니다. 새 Linux 빌드·재양자화 도구는 Orange Pi에서 별도 실행 확인이 필요합니다.

## 아직 확보하지 못한 원본

실제 학습 노트북(.ipynb), 학습 데이터 전체, LoRA 병합·GGUF 변환·양자화 당시 프로젝트 전용 실행 스크립트는 전달 파일에서 확인되지 않았습니다. 자료가 확보되면 원본으로 추가합니다. 제공되지 않은 학습 코드를 원본으로 표시하지 않습니다.
