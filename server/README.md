# Orange Pi 서버 빌드와 실행

최종 시연은 Orange Pi 5 Plus의 CPU 추론으로 수행했습니다. 검증 서버 커밋 `0fc7e1716f12c0fcaafd621d3413655da54667ee`의 전체 llama.cpp 소스를 포함했습니다.

## 새 환경 준비

Debian/Ubuntu 계열 예시입니다. OS에 맞게 패키지 이름을 확인하세요.

```sh
sudo apt update
sudo apt install -y build-essential cmake pkg-config libcurl4-openssl-dev python3
git clone https://github.com/choiganko/TTV.git
cd TTV
python3 scripts/download_models.py --model Q8_0 --output ~/ttv
bash server/build_and_run.sh build
bash server/build_and_run.sh serve
```

`build_and_run.sh`는 이번 정리 과정에서 추가한 도구로 포함 소스를 `.local/`에 풀어 빌드합니다. 이 도구로 Orange Pi 전체 설치를 재실행한 결과는 아직 없습니다.

기본값: 모델 `~/ttv/ttv-hospital-sonnet-1b-Q8_0.gguf`, host `0.0.0.0`, port `8080`, threads `4`, ctx-size `2048`, parallel `1`, GPU layers `0`. `MODEL`, `HOST`, `PORT`, `THREADS` 환경변수로 변경할 수 있습니다.

```sh
curl http://127.0.0.1:8080/health
```

`{"status":"ok"}`를 확인한 뒤 앱에 `http://<ORANGE_PI_IP>:8080`을 저장합니다. 터미널을 닫으면 서버가 종료될 수 있습니다. 자동 기동 서비스는 구성하지 않았으며 다른 네트워크에서는 허용된 VPN 경로가 필요합니다.

## 기존 설치 환경의 수동 실행

```sh
~/llama.cpp/build/bin/llama-server \
  -m ~/ttv/ttv-hospital-sonnet-1b-Q8_0.gguf \
  --host 0.0.0.0 --port 8080 --jinja \
  --ctx-size 2048 --threads 4 --parallel 1 -ngl 0
```

## 재양자화와 측정

제공된 F16과 평가 설정에 기록된 `dd099a6` 소스로 재양자화할 수 있습니다. 다음 도구는 새 보조 도구이며 과거 프로젝트의 원본 스크립트는 아닙니다. 생성 바이트가 제공 모델과 같다고 보장하지 않습니다.

```sh
python3 scripts/download_models.py --model F16 --output ~/ttv
bash scripts/quantize_existing_f16.sh ~/ttv/ttv-hospital-sonnet-1b-F16-002.gguf ~/ttv/requantized-Q8_0.gguf Q8_0
python3 scripts/benchmark.py --server http://<ORANGE_PI_IP>:8080 --rounds 3
```

원본 PowerShell과 응답은 `benchmarks/orangepi-20261125/`에 보존했습니다. 원본에는 당시 PC 경로가 있으므로 새 실행에는 `scripts/benchmark.py`를 사용하세요.
