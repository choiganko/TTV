# TTV

**Built with Llama**

청각장애인을 위한 병원 대화 지원 Android 앱입니다. 병원 안내를 자막으로 확인하고, 핵심정보를 살펴본 뒤, 사용자가 선택하고 수정한 답변을 음성으로 전달합니다.

## 주요 기능

- 한국어 음성인식(STT)과 직접 입력, 확정 전 자막 수정
- 날짜·시간·준비물의 규칙 기반 추출과 지원 범위 내 정정·부정 처리
- Orange Pi의 모델 서버에서 상황별 추천답변 생성
- 후보 선택·수정 후 사용자가 실행하는 음성 출력(TTS)
- 대화 저장·재열기·삭제와 글자 크기·표시·읽기 속도 설정

## 전체 흐름

직원 말 듣기 → 자막 확인·수정 → **안내 추가** → 핵심정보·추천답변 확인 → 후보 선택·수정 → **답변 읽어주기** → 대화 저장·기록 확인

안내 추가를 누르면 확정한 텍스트가 추천 서버로 전송됩니다. 핵심정보 추출은 앱에서 수행합니다. STT와 TTS는 Android 서비스를 사용하며, 음성인식 환경에 따라 인터넷 연결이 필요할 수 있습니다.

## 구성

| 구성 | 역할 |
| --- | --- |
| Android 앱 | STT, 핵심정보 표시, 후보 편집, TTS, 대화 기록 |
| Orange Pi 5 Plus | llama-server와 Q8_0 GGUF 모델을 이용한 CPU 추론 |
| HTTP API | GET /health, POST /v1/chat/completions |

## 실행 방법

1. 저장소 루트의 `settings.gradle.kts`를 기준으로 Android Studio에서 프로젝트를 엽니다.
2. Android SDK 36과 Gradle 의존성을 설치하고 동기화합니다. SDK 위치는 각 PC에서 설정합니다.
3. Android 에뮬레이터 또는 지원 Android 단말을 준비합니다. 프로젝트 minSdk는 24입니다.
4. [Orange Pi 실행 안내](server/README.md)에 따라 모델 서버를 실행합니다.
5. 앱 설정에 `http://<ORANGE_PI_IP>:8080`을 저장하고 **서버 연결 확인**을 누릅니다.
6. **연결됨 · 모델 준비 완료**를 확인한 뒤 대화 화면에서 안내를 입력하고 **안내 추가**를 누릅니다.

앱 빌드 설정은 AGP 8.13.2, Kotlin 2.0.21, Gradle Wrapper 8.13입니다. Android Studio에서 호환되는 Gradle JDK를 사용하세요. iOS 직접 설치는 지원하지 않습니다.

## 모델 소개

시연 모델은 `ttv-hospital-sonnet-1b-Q8_0.gguf`이며 파일 크기는 약 1.32GB입니다. F16 약 2.48GB보다 작아 Orange Pi 배치에 사용했습니다. 모델은 짧고 공손한 한국어 답변 후보 3개를 담은 JSON 출력을 요청받습니다.

Q8_0, Q4_K_M, Q5_K_M, F16 모델과 이전 LoRA 어댑터를 같은 저장소의 [전체 모델 Release](https://github.com/choiganko/TTV/releases/tag/ttv-complete-20261208)에 제공합니다. [모델 안내](models/README.md)와 [SHA-256 목록](models/manifest.json)을 참고하세요. F16은 분할 패키지를 다운로드 도구가 다시 합칩니다.

```sh
python3 scripts/download_models.py --model Q8_0 --output ~/ttv
# 모델 4종과 이전 LoRA 어댑터를 모두 다운로드
python3 scripts/download_models.py --all --output ~/ttv
```

가중치는 Llama 3.2 Community License를 따르며 각 패키지에 라이선스, 고지문, 사용 정책을 동봉했습니다. 배포 모델 표시명은 **Llama-TTV-Hospital-Sonnet-1B**입니다. 과거 제공 파일명은 앱 호환을 위해 유지합니다.

## 전체 자료 위치

| 자료 | 위치 |
| --- | --- |
| Android 앱 소스·리소스·테스트 | [app](app/) |
| Orange Pi 실측 원본 스크립트·요청·결과 | [benchmarks/orangepi-20261125](benchmarks/orangepi-20261125/) |
| 양자화 평가 입력·출력·비교표 | [benchmarks/quantization](benchmarks/quantization/) |
| PC 사전 시험 원본 | [benchmarks/pc](benchmarks/pc/) |
| 휴대 가능한 재측정 도구 | [scripts/benchmark.py](scripts/benchmark.py) |
| 모델 다운로드·F16 복원 도구 | [scripts/download_models.py](scripts/download_models.py) |
| 서버 빌드·실행 도구 | [server/build_and_run.sh](server/build_and_run.sh) |
| 제공된 F16을 이용한 재양자화 도구 | [scripts/quantize_existing_f16.sh](scripts/quantize_existing_f16.sh) |
| 실제 서버·양자화 평가 버전의 llama.cpp 전체 소스 | [third_party](third_party/) |
| GGUF 4종·이전 LoRA 전체 파일 | [GitHub Release](https://github.com/choiganko/TTV/releases/tag/ttv-complete-20261208) |
| 자료 출처와 원본 확보 범위 | [PROVENANCE.md](PROVENANCE.md) |

서버 빌드·다운로드·재양자화·휴대용 측정 도구는 저장소 정리 과정에서 추가했습니다. 과거 실험의 원본 실행 스크립트와 구분합니다. 원본 학습 노트북, 학습 데이터 전체, 과거 프로젝트 전용 양자화 스크립트는 전달 자료에서 확인되지 않았습니다. 이전 LoRA가 최종 Sonnet GGUF의 직접 원본인지는 확인되지 않았습니다.

## 검증 결과

| 항목 | Windows PC 사전 시험 | Orange Pi 시험 |
| --- | --- | --- |
| 모델 | Q8_0 | Q8_0 |
| 요청 수 | 5건 | 같은 입력 5종을 3회, 총 15건 |
| 평균 | 3.45초 | 3.69초 |
| 범위 | 2.90~4.05초 | 3.16~4.15초 |
| 후보 3개 JSON | 5/5건 | 15/15건 |

Orange Pi 결과는 2026년 11월 25일, 모델이 로드된 상태에서 LAN HTTP 요청 시작부터 전체 응답 본문 수신까지 측정했습니다. 프롬프트 캐시 재사용이 있으며, 초기 로딩·STT·TTS·앱 UI 표시 시간은 포함하지 않습니다. 빌드와 캐시 등 조건이 달라 CPU 성능만의 비교는 어렵습니다.

앱 전체 흐름의 검증 완료는 팀에서 확인했습니다. 이 저장소 정리 과정에서 Android 빌드와 단위시험을 재실행하지 않았습니다. 기존 로컬 오프라인 빌드는 Gradle 의존성 부족으로 완료하지 못했습니다.

## 현재 한계

- “다음 주 월요일에는 이용할 수 없습니다”에 월요일 상담을 묻는 후보가 나오는 의미 오류가 관측되었습니다.
- JSON 형식 통과가 추천 문장의 의미 정확성을 보장하지 않습니다. 사용자가 원문과 후보를 확인하고 수정한 뒤 읽어주기를 실행합니다.
- 실물 Android 기종별 시험, 장시간·동시 요청, VPN 성능, 서버 자동 기동은 별도 검증 대상입니다.

## 개발문서 6종

각 문서의 PDF와 HWP는 [docs/development](docs/development/)에 있습니다.

1. 프로젝트 수행계획서
2. 요구사항 명세서
3. 시스템 설계서
4. 상세 설계서
5. 시험 계획 및 결과서
6. 사용자 매뉴얼

문서명·서식이 학교의 지정 목록과 일치하는지는 최종 확인이 필요합니다.

## 팀

8분반 9팀 TTV: 최건희, 정진혁, 김승철, 김용식

프로젝트 자체 코드의 별도 오픈소스 라이선스는 팀에서 확정할 예정입니다. 외부 소스는 각 원본 라이선스, 모델은 [Llama 3.2 라이선스](models/LLAMA-3.2-LICENSE.txt)와 [사용 정책](models/LLAMA-3.2-USE-POLICY.md)을 따릅니다.
