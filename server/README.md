# Orange Pi 추천 서버 실행

기존에 구축한 llama.cpp와 모델 파일이 있는 Orange Pi 환경의 실행 방법입니다. 최초 OS 설치와 llama.cpp 빌드는 이 안내의 자동화 범위에 포함하지 않습니다.

## 준비

- `~/llama.cpp/build/bin/llama-server`
- `~/ttv/ttv-hospital-sonnet-1b-Q8_0.gguf`
- 앱에서 Orange Pi에 도달 가능한 LAN 또는 허용된 VPN 경로

## 실행

Orange Pi의 SSH 터미널에서 다음 명령을 실행합니다.

```sh
~/llama.cpp/build/bin/llama-server \
  -m ~/ttv/ttv-hospital-sonnet-1b-Q8_0.gguf \
  --host 0.0.0.0 --port 8080 --jinja \
  --ctx-size 2048 --threads 4 --parallel 1 -ngl 0
```

`model loaded`, `listening` 메시지를 확인한 뒤 앱을 실행할 장치에서 `http://<ORANGE_PI_IP>:8080/health`에 접속합니다. `{"status":"ok"}`이면 준비 완료입니다. 앱 설정에는 `/health`를 제외한 기본 주소를 저장합니다.

이 실행 방식은 터미널을 닫으면 종료될 수 있습니다. 자동 기동 서비스는 이 저장소에서 구성하지 않았습니다. 다른 네트워크에서는 LAN 사설 IP에 직접 접근할 수 없으므로 VPN 주소와 접근 권한을 확인합니다. API 인증과 접근 제한은 실제 운영 환경에 맞게 설정해야 합니다.

## 요청 계약

- 상태 확인: `GET /health`
- 후보 생성: `POST /v1/chat/completions`
- 옵션: `temperature=0`, `top_k=1`, `max_tokens=160`, `stream=false`
- `choices[0].message.content`를 JSON으로 해석하여 `추천답변` 배열을 사용합니다.

검증 서버 빌드: `b12736-0fc7e1716`. 1개 슬롯에서 순차 요청을 측정했습니다.
