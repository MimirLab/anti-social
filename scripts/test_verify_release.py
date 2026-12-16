"""Offline regression checks for the Android release gate."""
import copy
import hashlib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import verify_release as check


TAG = 'v1.2.3'
COMMIT = '1' * 40
APK = b'apk'
HASH = hashlib.sha256(APK).hexdigest()
VERSIONED = 'anti-social-1.2.3-preview.apk'
SOURCE = 'anti-social-1.2.3-source.zip'
URL = f'https://github.com/{check.REPO}/releases/download/{TAG}/'
API = f'https://api.github.com/repos/{check.REPO}/releases/assets/'


def fixture():
    files = {check.ALIAS: APK, VERSIONED: APK, SOURCE: b'source'}
    files['SHA256SUMS'] = ''.join(f'{hashlib.sha256(data).hexdigest()}  {name}\n'
                                  for name, data in files.items()).encode()
    assets = [{'name': name, 'state': 'uploaded', 'size': len(data), 'id': i, 'url': API + str(i),
               'digest': 'sha256:' + hashlib.sha256(data).hexdigest(),
               'browser_download_url': URL + name} for i, (name, data) in enumerate(files.items(), 1)]
    return dict(id=3, tag_name=TAG, draft=False, prerelease=False, assets=assets), files


class ReleaseTests(unittest.TestCase):
    def setUp(self):
        self.latest, self.files = fixture()
        self.feed = copy.deepcopy(self.latest)

    def validate(self):
        return check.release_assets(check.REPO, TAG, self.latest, [self.feed], HASH)

    def test_both_apks_are_identical_and_prereleases_skipped(self):
        entries = [dict(self.feed, draft=True, id=4), dict(self.feed, prerelease=True, id=5), self.feed]
        files = check.release_assets(check.REPO, TAG, self.latest, entries, HASH)
        self.assertEqual(files[VERSIONED], files[check.ALIAS])

    def test_stale_list_and_latest_fail_independently(self):
        for doc in (self.feed, self.latest):
            doc['tag_name'] = 'v1.2.2'
            with self.assertRaises(ValueError):
                self.validate()
            doc['tag_name'] = TAG

    def test_missing_or_wrong_asset_on_either_surface(self):
        for doc in (self.feed, self.latest):
            for asset in doc['assets']:
                original = asset.copy()
                for field, bad in [('state', 'starter'), ('size', 0), ('digest', 'sha256:' + '3' * 64),
                                   ('browser_download_url', URL + 'old.apk')]:
                    asset[field] = bad
                    with self.subTest(name=asset['name'], field=field), self.assertRaises(ValueError):
                        self.validate()
                    asset.update(original)
            doc['assets'].pop(0)
            with self.assertRaises(ValueError):
                self.validate()
            doc['assets'] = copy.deepcopy(fixture()[0]['assets'])

    def test_ambiguous_and_different_apks_fail(self):
        self.feed['assets'].append(self.feed['assets'][0].copy())
        with self.assertRaises(ValueError):
            self.validate()
        self.feed['assets'][-1]['name'] = 'other.apk'
        with self.assertRaises(ValueError):
            self.validate()
        with self.assertRaises(ValueError):
            check.release_assets(check.REPO, TAG, self.latest, [self.latest], '0' * 64)

    def test_permanent_link_must_redirect_to_the_right_tag(self):
        def curl(args, **kwargs):
            args[args.index('-D') + 1].write_text('Location: ' + URL.replace(TAG, 'v1.2.2') + check.ALIAS + '\r\n')
            return b'200'
        with tempfile.TemporaryDirectory() as folder, patch.object(check.subprocess, 'check_output', curl):
            with self.assertRaisesRegex(ValueError, 'redirects'):
                check.download('https://example.org', Path(folder)/check.ALIAS, 100, URL + check.ALIAS)

    def test_api_must_point_to_same_asset(self):
        alias = self.feed['assets'][0]
        for url in ['https://example.org/1', API + '9']:
            alias.update(id=9, url=url)
            with self.assertRaises(ValueError):
                self.validate()

    def test_api_requests_binary_and_rejects_partial_download(self):
        with tempfile.TemporaryDirectory() as folder, patch.object(
                check.subprocess, 'check_output', return_value=b'206') as curl:
            with self.assertRaisesRegex(ValueError, 'Incomplete'):
                check.download(API + '1', Path(folder)/check.ALIAS, 100)
            self.assertIn('Accept: application/octet-stream', curl.call_args.args[0])

    def test_only_exhausted_actions_api_quota_can_use_read_access(self):
        with tempfile.TemporaryDirectory() as folder, patch.dict(
                check.os.environ, {'GH_TOKEN': 'test-only', 'GITHUB_ACTIONS': 'true'}):
            path = Path(folder)/check.ALIAS
            for url, status, remaining, actions, fallback in [
                    (API + '1', b'403', 0, 'true', True),
                    (API + '1', b'429', 0, 'true', True),
                    (API + '1', b'403', 1, 'true', False),
                    (API + '1', b'404', 0, 'true', False),
                    (API + '1', b'403', 0, 'false', False),
                    (URL + check.ALIAS, b'403', 0, 'true', False),
                    (API.replace(check.REPO, 'other/repo') + '1', b'403', 0, 'true', False)]:
                check.os.environ['GITHUB_ACTIONS'] = actions
                path.with_suffix('.headers').write_bytes(f'X-RateLimit-Remaining: {remaining}\r\n'.encode())
                error = check.subprocess.CalledProcessError(22, 'curl', output=status)
                with patch.object(check.subprocess, 'check_output', side_effect=[error, b'200']) as curl, \
                        patch('builtins.print'):
                    if fallback:
                        check.download(url, path, 100)
                        self.assertNotIn('test-only', str(curl.call_args.args))
                        self.assertIn(b'Bearer test-only', curl.call_args.kwargs['input'])
                        self.assertNotIn('--location-trusted', curl.call_args.args[0])
                    else:
                        with self.assertRaises(check.subprocess.CalledProcessError):
                            check.download(url, path, 100)
                        self.assertEqual(curl.call_count, 1)

    def test_downloaded_body_is_verified_even_when_github_reports_success(self):
        def api(repo, suffix):
            if suffix.startswith('commits/'):
                return {'sha': COMMIT}
            return self.latest if suffix.endswith('/latest') else [self.feed]

        bad_api = False

        def fetch(url, path, limit, redirect=None):
            path.write_bytes(b'bad' if bad_api and url == API + '1' else self.files[path.name])
        with patch.object(check, 'metadata', api), patch.object(check, 'download', fetch), \
                patch.object(check.time, 'sleep'), patch.object(check, 'android_identity') as identity, \
                patch('builtins.print'):
            check.verify(check.REPO, TAG, 12, HASH)
            identity.assert_called_once()
            for name in [check.ALIAS, 'SHA256SUMS']:
                prior = self.files[name]
                self.files[name] = b'bad'
                with self.assertRaises(ValueError):
                    check.verify(check.REPO, TAG, 12, HASH)
                self.files[name] = prior
            bad_api = True
            with self.assertRaisesRegex(ValueError, 'Wrong APK bytes'):
                check.verify(check.REPO, TAG, 12, HASH)

    def test_android_identity_checks_build_signature_and_git_revision(self):
        self.assertEqual(check.version('versionCode = 12; versionName = "1.2.3"'), (TAG, 12))
        with tempfile.TemporaryDirectory() as temp, patch.dict(check.os.environ, {'ANDROID_HOME': temp}):
            tools = Path(temp)/'build-tools/36.0.0'
            for directory in [tools, tools.parent/'37.0.0']:
                directory.mkdir(parents=True)
                for tool in ['aapt2', 'apksigner']:
                    (directory/tool).touch()
            apk = Path(temp)/check.ALIAS
            with zipfile.ZipFile(apk, 'w') as archive:
                archive.writestr('META-INF/version-control-info.textproto', f'revision: "{COMMIT}"')
            cert = 'Signer #1 certificate SHA-256 digest: ' + check.SIGNER
            info = "package: name='app.antisocial.android' versionCode='12' versionName='1.2.3'"
            with patch.object(check.subprocess, 'check_output', side_effect=[cert, info]) as sdk:
                check.android_identity(apk, TAG, 12, COMMIT)
                self.assertEqual([c.args[0][0] for c in sdk.call_args_list], [tools/'apksigner', tools/'aapt2'])
            for signer, package, rev in [(cert, info, '2'*40), ('wrong', info, COMMIT),
                                         (cert.replace(check.SIGNER, 'b'*64), info, COMMIT),
                                         (cert, info.replace("'12'", "'11'"), COMMIT),
                                         (cert, info + '\napplication-debuggable', COMMIT)]:
                with patch.object(check.subprocess, 'check_output', side_effect=[signer, package]), \
                        self.assertRaises(ValueError):
                    check.android_identity(apk, TAG, 12, rev)


if __name__ == '__main__':
    unittest.main()
