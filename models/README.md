# Llama-TTV 모델 배포

**Built with Llama**

[전체 모델 다운로드](https://github.com/choiganko/TTV/releases/tag/ttv-complete-20261208)

| 모델 | 원본 크기(bytes) | 용도 |
| --- | --- | --- |
| Q8_0 | 1,321,082,688 | 실제 Orange Pi 시연 모델 |
| Q4_K_M | 807,694,144 | 비교용 양자화 모델 |
| Q5_K_M | 911,503,168 | 제공된 추가 양자화 모델, 별도 실측 없음 |
| F16 | 2,479,595,328 | 제공된 기준 모델, 분할 배포 후 복원 |
| 2026-10-11 LoRA | 어댑터·토크나이저·설정·training_args.bin | 이전 자료, 최종 Sonnet 모델과 계보 일치 미확인 |

## 다운로드와 복원

Python 3 표준 라이브러리만 사용합니다.

```sh
python3 scripts/download_models.py --model Q8_0 --output ~/ttv
python3 scripts/download_models.py --model F16 --output ~/ttv
python3 scripts/download_models.py --all --output ~/ttv
```

ZIP의 SHA-256 확인 후 추출하고 최종 GGUF의 SHA-256도 검증합니다. F16은 `.part01`과 `.part02`를 순서대로 합칩니다. 검증값과 URL은 [manifest.json](manifest.json)에 있습니다. 전체 다운로드에는 패키지 캐시·추출본·F16 분할본을 위한 추가 디스크 공간이 필요합니다.

배포 패키지 이름에는 Llama를 앞에 표시했습니다. 내부의 기존 GGUF 이름은 유지합니다. GGUF는 모델 가중치 파일입니다.

## 라이선스와 알려진 한계

기본 모델은 전달 인수인계와 어댑터 설정의 `meta-llama/Llama-3.2-1B-Instruct`입니다. 모든 모델 패키지에 Llama 3.2 라이선스, 고지문, 사용 정책을 포함했습니다. 부정·정정 의미 오류가 관측되었으므로 사용자가 후보를 검토하고 수정합니다.

기존 비교자료에서 Q8_0은 Q4보다 기준 출력 문구를 더 자주 유지했습니다. 문구 일치율은 의미 정확도가 아닙니다. 원본 학습 노트북과 학습 데이터 전체는 현재 확보되지 않았으며, 10월 LoRA와 11월 최종 Sonnet GGUF의 직접 계보는 확인되지 않았습니다.
