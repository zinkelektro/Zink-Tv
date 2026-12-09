#!/usr/bin/env python3
"""Validate the public configuration before publishing."""
import json
import re
import sys
from pathlib import Path
from urllib.parse import urlsplit


def validate(config):
    if type(config.get('version')) is not int or config['version'] != 1:
        raise ValueError('version must be 1')
    servers = config.get('servers')
    if not isinstance(servers, list) or len(servers) > 20:
        raise ValueError('servers must be an array of at most 20 objects')
    ids = set()
    for s in servers:
        if not isinstance(s, dict):
            raise ValueError('each server must be an object')
        key = s.get('id')
        if not isinstance(key, str) or not re.fullmatch(r'[A-Za-z0-9_-]{1,64}', key) or key in ids:
            raise ValueError(f'invalid or duplicate id: {key!r}')
        ids.add(key)
        if not isinstance(s.get('name'), str) or not s['name'].strip():
            raise ValueError(f'{key}: missing name')
        if s.get('type') not in ('api', 'm3u'):
            raise ValueError(f'{key}: invalid type')
        if not isinstance(s.get('url'), str) or any(c.isspace() for c in s['url']):
            raise ValueError(f'{key}: invalid URL')
        u = urlsplit(s['url'])
        if u.scheme != 'https' or not u.hostname or u.username is not None or u.fragment:
            raise ValueError(f'{key}: use HTTPS without embedded credentials or fragments')
        if type(s.get('enabled')) is not bool:
            raise ValueError(f'{key}: enabled must be true or false')
        if type(s.get('priority')) is not int or not 1 <= s['priority'] <= 10000:
            raise ValueError(f'{key}: priority must be 1–10000')
    return sorted((s for s in servers if s['enabled']), key=lambda s: s['priority'])


if __name__ == '__main__':
    try:
        path = Path(sys.argv[1] if len(sys.argv) > 1 else 'config/servers.json')
        if path.stat().st_size > 262144:
            raise ValueError('config exceeds 256 KiB')
        active = validate(json.loads(path.read_text(encoding='utf-8')))
        print('Valid:', ', '.join(s['id'] for s in active) or '(no active servers)')
    except (ValueError, TypeError, OSError, AttributeError) as exc:
        sys.exit(f'Invalid config: {exc}')
