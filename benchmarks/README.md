# 평가 코드와 원본 결과

| 폴더 | 자료 | 해석 범위 |
| --- | --- | --- |
| orangepi-20261125 | 원본 benchmark.ps1, 15회 응답, 결과·요약 JSON, 서버 props, 요약·CSV | 모델 로드 후 LAN 요청부터 전체 본문 수신까지 |
| quantization | 제공 평가 입력 JSONL, 출력 CSV, 비교표, 설정표 | Colab CPU 2스레드, Orange Pi 실측과 구분 |
| pc | 기존 Windows Q8_0 요청 결과와 로그 | 5건 사전 시험 |
| legacy | 별도 ttv_test_results_v1.csv | 이전 시험, 최종 시연 성능에 합산하지 않음 |

Orange Pi 평균 3.689초, 범위 3.164~4.151초, JSON·후보 3개 형식 15/15건. 초기 로딩·STT·TTS·UI 시간은 포함하지 않습니다. 원문과 후보의 의미 불일치가 남아 있습니다.

`scripts/benchmark.py`는 원본과 같은 5개 입력·앱 프롬프트·생성 옵션을 사용하는 새 도구입니다. 원본 이력은 보존하고 새 결과는 별도 폴더에 저장합니다.
