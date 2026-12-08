"""Portable replay of the app prompt; records request-to-full-response latency."""
import argparse
import json
from pathlib import Path
import re
import statistics
import time
import urllib.error
import urllib.request

INPUTS = [
    '검사실은 2층입니다.',
    '결과 설명은 전화가 아니라 대면 진료로 진행됩니다.',
    '안내드린 금요일이 아니라 다음 주 월요일에 방문하셔야 합니다.',
    '검사 결과 상담 예약은 유지되지만 다음 주 월요일에는 이용할 수 없습니다.',
    '검사에 필요한 서류는 신분증... 아니, 정확히는 진료의뢰서입니다.',
]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--server', required=True, help='http://ORANGE_PI_IP:8080')
    parser.add_argument('--rounds', type=int, default=3)
    parser.add_argument('--output', type=Path, default=Path('benchmark-output'))
    args = parser.parse_args()
    if args.rounds < 1:
        parser.error('--rounds must be positive')
    root = Path(__file__).resolve().parents[1]
    source = (root / 'app/src/main/java/com/example/ttv/ReplySuggester.kt').read_text(encoding='utf-8')
    match = re.search(r'REPLY_INSTRUCTION = """(.*?)"""', source, re.S)
    if not match:
        raise ValueError('App prompt not found')
    args.output.mkdir(parents=True, exist_ok=True)
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    rows = []
    for round_index in range(1, args.rounds + 1):
        for case, text in enumerate(INPUTS, 1):
            payload = {'messages': [{'role': 'user', 'content': match[1] + '\n\n상대방 발화: ' + text}],
                       'temperature': 0, 'top_k': 1, 'max_tokens': 160, 'stream': False}
            request = urllib.request.Request(args.server.rstrip('/') + '/v1/chat/completions',
                                            data=json.dumps(payload).encode('utf-8'),
                                            headers={'Content-Type': 'application/json'}, method='POST')
            start = time.perf_counter()
            try:
                with opener.open(request, timeout=65) as response:
                    raw = response.read()
                    elapsed = time.perf_counter() - start
                    envelope = json.loads(raw)
                    content = envelope['choices'][0]['message']['content']
                    valid, count = False, 0
                    try:
                        candidates = json.loads(content)['추천답변']
                        valid = isinstance(candidates, list) and all(isinstance(s, str) for s in candidates)
                        count = len(candidates) if valid else 0
                    except (ValueError, KeyError, TypeError):
                        pass
                    row = {'round': round_index, 'case': case, 'input': text, 'seconds': elapsed,
                           'http_status': response.status, 'valid_json': valid, 'candidate_count': count,
                           'output': content, 'server_timings': envelope.get('timings')}
            except (OSError, ValueError, KeyError, IndexError) as error:
                row = {'round': round_index, 'case': case, 'input': text,
                       'seconds': time.perf_counter() - start, 'error': str(error)}
            rows.append(row)
            (args.output / 'results.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding='utf-8')
            print(round_index, case, round(row['seconds'], 3), 'seconds', flush=True)
    success = [r for r in rows if r.get('http_status') == 200]
    values = [r['seconds'] for r in success]
    summary = {'requests': len(rows), 'successful_requests': len(success),
               'mean_seconds': statistics.mean(values) if values else None,
               'min_seconds': min(values) if values else None, 'max_seconds': max(values) if values else None,
               'three_candidates_count': sum(r.get('candidate_count') == 3 for r in rows),
               'valid_json_count': sum(r.get('valid_json', False) for r in rows)}
    (args.output / 'summary.json').write_text(json.dumps(summary, indent=2), encoding='utf-8')
    print(json.dumps(summary, indent=2))
    if len(success) != len(rows):
        raise SystemExit(1)

if __name__ == '__main__':
    main()
