#!/usr/bin/env python3
"""Loopback-only emulator test relay. Production hosting remains a separate deployment."""
import argparse
import json
import math
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.request import Request, urlopen

CHOICES = {
    'READ_SUMMARY': '현재 차량의 잔량이나 주행 가능 거리 또는 요약을 읽어 달라는 요청',
    'SKIP': '현재 추천을 건너뛰거나 다음 추천을 보여 달라는 요청',
    'CLOSE_CARD': '현재 추천 카드를 닫거나 숨겨 달라는 요청',
    'UNKNOWN': '위 세 가지 요청과 관계없거나 불분명한 말. 길 안내, 충전 목표, 체크리스트 등 미지원 요청도 포함',
}


def upstream(path, body=None):
    payload = None if body is None else json.dumps(body, ensure_ascii=False).encode()
    request = Request('https://api.typesafe.ai/v1/' + path, data=payload, headers={
        'Authorization': 'Bearer ' + os.environ['TYPESAFE_API_KEY'],
        'Content-Type': 'application/json',
    })
    with urlopen(request, timeout=5) as response:
        raw = response.read(131073)
        if len(raw) > 131072:
            raise ValueError('Upstream response too large')
        return json.loads(raw)


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        # Never log recognized speech, upstream errors, credentials, or headers.
        pass

    def reply(self, status, body):
        raw = json.dumps(body).encode()
        self.send_response(status)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        if self.path != '/health':
            return self.reply(404, {})
        try:
            upstream('models')
            self.reply(200, {'ready': True})
        except Exception:
            self.reply(503, {'ready': False})

    def do_POST(self):
        if self.path != '/voice/choice':
            return self.reply(404, {})
        try:
            length = int(self.headers.get('Content-Length', '0'))
            if not 0 < length <= 4096:
                return self.reply(400, {'error': 'invalid_request'})
            body = json.loads(self.rfile.read(length))
            text = body.get('text')
            if not isinstance(text, str) or not 0 < len(text.strip()) <= 400:
                return self.reply(400, {'error': 'invalid_text'})
            requested = body.get('availableCommands', list(CHOICES))
            if not isinstance(requested, list) or not all(isinstance(item, str) for item in requested):
                return self.reply(400, {'error': 'invalid_commands'})
            criteria = {key: value for key, value in CHOICES.items() if key in requested or key == 'UNKNOWN'}
            if len(criteria) < 2:
                return self.reply(400, {'error': 'no_available_commands'})
            result = upstream('systemone', {
                'model': os.environ.get('TYPESAFE_MODEL', 'jev-1.14.0'),
                'state': {'utterance': text},
                'questions': {'command': {
                    'type': 'choice',
                    'instructions': '한국어 차량 앱 발화의 의도 하나를 고르세요. 명확한 요청이 아니거나 미지원 기능이면 UNKNOWN을 고르세요.',
                    'criteria': criteria,
                }},
            })['answers']['command']
            choice = result['choice']
            confidence = float(result['confidence'])
            if choice not in criteria or not math.isfinite(confidence) or not 0 <= confidence <= 1:
                raise ValueError('Invalid choice')
            self.reply(200, {'command': choice if confidence >= 0.6 else 'UNKNOWN', 'confidence': confidence})
        except (ValueError, KeyError, TypeError):
            self.reply(400, {'error': 'invalid_request_or_response'})
        except Exception:
            self.reply(503, {'error': 'upstream_unavailable'})


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--env-file', type=Path)
    parser.add_argument('--port', type=int, default=8787)
    args = parser.parse_args()
    if args.env_file:
        for line in args.env_file.read_text().splitlines():
            if '=' in line and not line.lstrip().startswith('#'):
                key, value = line.split('=', 1)
                if key in ('TYPESAFE_API_KEY', 'TYPESAFE_MODEL'):
                    os.environ[key] = value.strip()
    if not os.environ.get('TYPESAFE_API_KEY'):
        parser.error('Set TYPESAFE_API_KEY in the server environment or a gitignored env file')
    print(f'Jev emulator relay listening on 127.0.0.1:{args.port}', flush=True)
    ThreadingHTTPServer(('127.0.0.1', args.port), Handler).serve_forever()


if __name__ == '__main__':
    main()
