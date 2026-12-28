"""Test the distributed CLI against an isolated HTTP fixture, never a real ledger."""
import contextlib
import base64
import importlib.util
import io
import json
import os
from pathlib import Path
import sys
import tempfile
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from unittest.mock import patch
import urllib.error
import urllib.parse
import zipfile

sys.dont_write_bytecode = True
SKILL = Path(__file__).resolve().parents[2] / 'main/resources/agent-skill/sonic-svc-digiledger'
spec = importlib.util.spec_from_file_location('digiledger', SKILL / 'scripts/digiledger.py')
client = importlib.util.module_from_spec(spec)
spec.loader.exec_module(client)
PNG = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aId0AAAAASUVORK5CYII=")


class Fixture(BaseHTTPRequestHandler):
    state = {'enabled': False, 'allowWrite': False, 'tokenConfigured': False}
    calls = []
    mode = 'ok'

    def log_message(self, *args):
        pass

    def respond(self, data, status=200, code=200):
        raw = json.dumps({'code': code, 'data': data, 'msg': '字段校验失败' if code != 200 else 'OK'}).encode('utf-8')
        self.send_response(status)
        self.send_header('Content-Type', 'application/json; charset=utf-8')
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        self.calls.append((self.command, self.path, self.headers.get('Authorization'), None))
        if self.path.startswith('/api/agent-resources/'):
            name = self.path.rsplit('/', 1)[1]
            if name == 'digiledger-skill.zip':
                output = io.BytesIO()
                with zipfile.ZipFile(output, 'w') as bundle:
                    for file in SKILL.rglob('*'):
                        if file.is_file() and '__pycache__' not in file.parts:
                            bundle.write(file, f'{SKILL.name}/{file.relative_to(SKILL).as_posix()}')
                raw, mime = output.getvalue(), 'application/zip'
            elif name in ('api.md', 'openapi.json'):
                raw = (SKILL / 'references' / name).read_bytes()
                mime = 'text/plain;charset=UTF-8' if name == 'api.md' else 'application/json'
            else:
                self.respond(None, status=404, code=404)
                return
            self.send_response(200)
            self.send_header('Content-Type', mime)
            if name.endswith('.zip'):
                self.send_header('Content-Disposition', 'attachment; filename=digiledger-skill.zip')
            self.end_headers()
            self.wfile.write(raw)
        elif self.path == '/api/settings/open-api':
            self.respond(self.state)
        elif self.mode == 'redirect' and self.path.startswith('/api/open/'):
            self.send_response(302)
            self.send_header('Location', '/should-not-receive-token')
            self.end_headers()
        elif self.mode == 'forbidden' and self.path.startswith('/api/open/'):
            self.respond(None, status=403, code=403)
        elif self.path.startswith('/api/open/v1/images/cover-preview?'):
            self.respond({'unavailable': True})
        elif self.path.startswith(('/api/open/v1/images/mtphotos/thumbnail/7', '/api/open/v1/assets/42/image?')):
            self.send_response(200)
            self.send_header('Content-Type', 'image/png')
            self.end_headers()
            self.wfile.write(PNG)
        elif self.path.startswith('/api/open/v1/images/mtphotos/search?'):
            self.respond({'items': [{'id': 7, 'thumbnailUrl': '/images/mtphotos/thumbnail/7'}]})
        elif self.path.startswith('/api/open/v1/assets'):
            self.respond({'records': [{'id': 42, 'name': '相机'}], 'total': 1, 'page': 1, 'pageSize': 20})
        else:
            self.respond([])

    def write(self):
        raw = self.rfile.read(int(self.headers.get('Content-Length', '0')))
        if self.path == '/api/open/v1/images/upload':
            self.calls.append((self.command, self.path, self.headers.get('Authorization'), raw))
            self.respond({'objectKey': 'uploads/cover.png'})
            return
        body = json.loads(raw or '{}')
        self.calls.append((self.command, self.path, self.headers.get('Authorization'), body))
        if self.path == '/api/settings/open-api/token':
            self.state.update(tokenConfigured=True, tokenPrefix='dl_demo')
            self.respond({'token': 'dl_demo_preview_only'})
        elif self.path == '/api/settings/open-api':
            self.state.update(body)
            self.respond(None)
        elif self.mode == 'business-error':
            self.respond(None, code=400)
        else:
            self.respond(42 if self.command == 'POST' else None)

    do_POST = write
    do_PATCH = write
    do_PUT = write
    do_DELETE = write


class SkillClientTest(unittest.TestCase):
    def setUp(self):
        Fixture.calls = []; Fixture.mode = 'ok'
        self.server = ThreadingHTTPServer(('127.0.0.1', 0), Fixture)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.env = patch.dict(os.environ, {'DIGILEDGER_API_URL': 'http://127.0.0.1:{}/api/open/v1'.format(self.server.server_port), 'DIGILEDGER_API_TOKEN': 'dl_test_secret'})
        self.env.start()

    def tearDown(self):
        self.env.stop(); self.server.shutdown(); self.server.server_close()

    def call(self, *args):
        return client.call(client.build_parser().parse_args(args))

    def test_inspect_and_image_commands(self):
        self.call('inspect', '--keyword', 'ABC', '--after-id', '9')
        self.assertEqual(Fixture.calls[-1][1], '/api/open/v1/assets/inspect?keyword=ABC&after_id=9&page_size=50')
        self.call('cover-search', '--query', 'camera')
        self.assertEqual(Fixture.calls[-1][1], '/api/open/v1/images/cover-search?query=camera')
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'preview.jpg'
            with self.assertRaises(ValueError):
                self.call('cover-preview', '--file-id', '7', '--output', str(path))
            self.assertFalse(path.exists())
            self.call('asset-image', '42', '--kind', 'sale', '--record-id', '8', '--output', str(path))
            self.assertEqual(Fixture.calls[-1][1], '/api/open/v1/assets/42/image?kind=sale&record_id=8&index=0')
            self.assertEqual(path.read_bytes(), PNG)

    def test_gallery_and_membership_commands(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'side.png'
            self.call('asset-image', '42', '--kind', 'gallery', '--index', '1', '--output', str(path))
            self.assertEqual(Fixture.calls[-1][1], '/api/open/v1/assets/42/image?kind=gallery&index=1')
            self.assertEqual(path.read_bytes(), PNG)
            payload = Path(directory) / 'intent.json'
            payload.write_text('{"renewalIntent":"PLANNED"}', encoding='utf-8')
            self.call('membership-intent', '4', '--json-file', str(payload))
            self.assertEqual(Fixture.calls[-1][:2], ('PATCH', '/api/open/v1/memberships/4/intent'))
            self.assertEqual(Fixture.calls[-1][3], {'renewalIntent': 'PLANNED'})
            payload.write_text('{"remainingBalance":32.5,"exhaustActiveRecords":false}', encoding='utf-8')
            self.call('membership-balance', '5', '--json-file', str(payload))
            self.assertEqual(Fixture.calls[-1][:2], ('PATCH', '/api/open/v1/memberships/5/balance'))
            self.assertEqual(Fixture.calls[-1][3], {'remainingBalance': 32.5, 'exhaustActiveRecords': False})

    @unittest.skipUnless(importlib.util.find_spec("PIL"), "Pillow 为可选依赖")
    def test_offline_cover_preserves_source_and_centers_subject(self):
        from PIL import Image
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / 'photo.png'
            target = Path(directory) / 'cover.jpg'
            image = Image.new("RGB", (300, 120), "white")
            image.paste("red", (210, 30, 270, 90))
            image.save(source)
            original = source.read_bytes()
            args = ['cover-preview', '--file', str(source), '--output', str(target)]
            with patch.dict(os.environ, {}, clear=True):
                with self.assertRaises(ValueError):
                    self.call(*args, '--subject', '900,200,100,500')
                self.call(*args, '--subject', '700,250,900,750')
                with self.assertRaises(FileExistsError):
                    self.call(*args)
            with Image.open(target) as preview:
                self.assertEqual(preview.width, preview.height)
                self.assertLess(preview.getpixel((preview.width // 2, preview.height // 2))[1], 20)
            self.assertEqual(source.read_bytes(), original)
            self.assertEqual(Fixture.calls, [])

    def test_keyword_query_is_encoded_and_result_is_unwrapped(self):
        result = self.call('list', '--keyword', '相机 & 镜头', '--tag-ids', '1,2', '--page', '2')
        self.assertEqual(result['records'][0]['id'], 42)
        method, url, token, _ = Fixture.calls[0]
        self.assertEqual(method, 'GET')
        self.assertEqual(token, 'Bearer dl_test_secret')
        self.assertEqual(urllib.parse.parse_qs(urllib.parse.urlsplit(url).query)['keyword'], ['相机 & 镜头'])

    def test_mtphotos_search_preview_import_and_local_upload(self):
        result = self.call('mtphotos-search', '--query', '索尼 相机', '--mode', 'CLIP', '--page', '2')
        self.assertEqual(result['items'][0]['id'], 7)
        query = urllib.parse.parse_qs(urllib.parse.urlsplit(Fixture.calls[-1][1]).query)
        self.assertEqual(query, {'query': ['索尼 相机'], 'mode': ['CLIP'], 'page': ['2']})
        with tempfile.TemporaryDirectory() as directory:
            preview = Path(directory) / 'preview.png'
            response = self.call('mtphotos-thumbnail', '7', '--output', str(preview))
            self.assertEqual(response['mimeType'], 'image/png')
            self.assertEqual(preview.read_bytes(), PNG)
            with self.assertRaises(FileExistsError):
                self.call('mtphotos-thumbnail', '7', '--output', str(preview))
            self.assertEqual(self.call('upload-image', '--file', str(preview))['objectKey'], 'uploads/cover.png')
            method, path, token, body = Fixture.calls[-1]
            self.assertEqual((method, path, token), ('POST', '/api/open/v1/images/upload', 'Bearer dl_test_secret'))
            self.assertIn(b'name="file"', body)
            self.assertIn(PNG, body)
        self.call('mtphotos-import', '7')
        self.assertEqual(Fixture.calls[-1][:2], ('POST', '/api/open/v1/images/mtphotos/import/7'))

    def test_purchase_and_wishlist_commands_use_record_ids_and_explicit_patch(self):
        with tempfile.TemporaryDirectory() as directory:
            payload = Path(directory) / 'patch.json'
            payload.write_text('{"notes":null}', encoding='utf-8')
            self.call('purchase-patch', '42', '7', '--json-file', str(payload))
            self.assertEqual(Fixture.calls[-1][:2], ('PATCH', '/api/open/v1/assets/42/purchases/7'))
            self.assertEqual(Fixture.calls[-1][-1], {'notes': None})
            payload.write_text('{"currentPrice":2999}', encoding='utf-8')
            self.call('wishlist-price', '8', '--json-file', str(payload))
            self.assertEqual(Fixture.calls[-1][:2], ('PATCH', '/api/open/v1/wishlist/8/price'))
            self.assertEqual(Fixture.calls[-1][-1], {'currentPrice': 2999})

    def test_agent_route_and_conversion_paths(self):
        with tempfile.TemporaryDirectory() as directory:
            payload = Path(directory) / 'body.json'
            for cmd, ids, method, path in [
                ('wishlist-purchase', ['8'], 'POST', 'wishlist/8/purchase'),
                ('route-link', ['1'], 'POST', 'upgrade-routes/1/links'),
                ('route-relation', ['1', '9'], 'PATCH', 'upgrade-routes/1/links/9/relation'),
                ('route-predecessor', ['1', '5'], 'PATCH', 'upgrade-routes/1/nodes/5/predecessor'),
            ]:
                data = {
                    'wishlist-purchase': {'name': '相机', 'categoryId': 3, 'status': '使用中',
                                          'purchases': [{'type': 'PRIMARY', 'price': 100, 'purchaseDate': '2026-10-09'}]},
                    'route-link': {'fromNodeId': 3, 'toNodeId': 5, 'relationType': 'PARALLEL'},
                    'route-relation': {'relationType': 'ALTERNATIVE'},
                    'route-predecessor': {'predecessorNodeId': 3, 'insert': False},
                }[cmd]
                payload.write_text(json.dumps(data), encoding='utf-8')
                self.call(cmd, *ids, '--json-file', str(payload))
                self.assertEqual(Fixture.calls[-1][:2], (method, '/api/open/v1/' + path))

    def test_route_map_create_and_edit_commands(self):
        with tempfile.TemporaryDirectory() as directory:
            payload = Path(directory) / 'body.json'
            payload.write_text(json.dumps({'name': '相机升级线', 'routeType': 'ACTUAL'}), encoding='utf-8')
            self.assertEqual(self.call('route-create', '--json-file', str(payload)), 42)
            self.assertEqual(Fixture.calls[-1][:2], ('POST', '/api/open/v1/upgrade-routes'))
            self.call('route-update', '1', '--json-file', str(payload))
            self.assertEqual(Fixture.calls[-1][:2], ('PUT', '/api/open/v1/upgrade-routes/1'))
        self.call('route-delete', '1')
        self.assertEqual(Fixture.calls[-1][:2], ('DELETE', '/api/open/v1/upgrade-routes/1'))
        with tempfile.TemporaryDirectory() as directory:
            payload = Path(directory) / 'node.json'
            payload.write_text(json.dumps({'nodeType': 'ASSET', 'assetId': 5, 'anchorNodeId': 3, 'position': 'AFTER'}), encoding='utf-8')
            self.assertEqual(self.call('route-node', '1', '--json-file', str(payload)), 42)
            self.assertEqual(Fixture.calls[-1][:2], ('POST', '/api/open/v1/upgrade-routes/1/nodes'))
            payload.write_text(json.dumps({'nodeType': 'ASSET', 'assetId': 5, 'label': '主力机'}), encoding='utf-8')
            self.call('route-node-update', '1', '5', '--json-file', str(payload))
            self.assertEqual(Fixture.calls[-1][:2], ('PUT', '/api/open/v1/upgrade-routes/1/nodes/5'))
        self.call('route-node-delete', '1', '5', '--reconnect')
        self.assertEqual(Fixture.calls[-1][:2], ('DELETE', '/api/open/v1/upgrade-routes/1/nodes/5?reconnect=True'))
        self.call('route-link-delete', '1', '9')
        self.assertEqual(Fixture.calls[-1][:2], ('DELETE', '/api/open/v1/upgrade-routes/1/links/9'))

    def test_create_and_patch_send_only_supplied_utf8_body(self):
        with tempfile.TemporaryDirectory() as directory:
            file = Path(directory) / 'payload.json'
            file.write_text(json.dumps({'name': '相机', 'categoryId': 3, 'status': '使用中'}), encoding='utf-8-sig')
            self.assertEqual(self.call('create', '--json-file', str(file)), 42)
            file.write_text('{"notes":"放在书房"}', encoding='utf-8')
            self.call('patch', '42', '--json-file', str(file))
        self.assertEqual(Fixture.calls[-1][0], 'PATCH')
        self.assertEqual(Fixture.calls[-1][-1], {'notes': '放在书房'})

    def test_business_error_is_not_retried_and_token_is_not_printed(self):
        Fixture.mode = 'business-error'
        with patch.object(sys, 'argv', ['digiledger', 'create', '--json-file', '-']), patch.object(sys, 'stdin', io.StringIO('{"name":"相机"}')):
            output, error = io.StringIO(), io.StringIO()
            with contextlib.redirect_stdout(output), contextlib.redirect_stderr(error):
                self.assertEqual(client.main(), 1)
        self.assertEqual(len(Fixture.calls), 1)
        self.assertIn('400', error.getvalue())
        self.assertNotIn('dl_test_secret', output.getvalue() + error.getvalue())

    def test_http_permissions_errors_fail(self):
        Fixture.mode = 'forbidden'
        with self.assertRaises(urllib.error.HTTPError) as error:
            self.call('get', '42')
        self.assertEqual(error.exception.code, 403)

    def test_does_not_follow_redirect_with_credentials(self):
        Fixture.mode = 'redirect'
        with self.assertRaises(urllib.error.HTTPError):
            self.call('list')
        self.assertEqual(len(Fixture.calls), 1)

    def test_rejects_invalid_url_or_pagination_without_network(self):
        with self.assertRaises(ValueError):
            self.call('list', '--page-size', '101')
        with patch.dict(os.environ, {'DIGILEDGER_API_URL': 'https://user:password@example.com/api/open/v1'}):
            with self.assertRaises(ValueError): self.call('list')
        self.assertEqual(len(Fixture.calls), 0)


if __name__ == '__main__':
    if len(sys.argv) == 3 and sys.argv[1] == '--serve-preview':
        server = ThreadingHTTPServer(('127.0.0.1', int(sys.argv[2])), Fixture)
        print('Isolated API preview fixture ready', flush=True)
        server.serve_forever()
    else:
        unittest.main()
