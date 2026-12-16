#!/usr/bin/env python3
"""Verify the public release list, Latest, and the actual Android download."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import time
import zipfile

ALIAS = 'anti-social.apk'
REPO = 'MimirLab/anti-social'
CONFIG = 'app/build.gradle.kts'
SIGNER = '4c58ec3dde2c796bd00c6fea106913d42aaaaa8b1c6dddb948d62278c8d4f5ac'


def require(condition, message):
    if not condition:
        raise ValueError(message)


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def version(config):
    name = re.search(r'\bversionName\s*=\s*"(\d+\.\d+\.\d+)"', config)
    code = re.search(r'\bversionCode\s*=\s*(\d+)\b', config)
    require(name and code, 'Missing Android release version')
    return 'v' + name[1], int(code[1])


def android_identity(apk, tag, code, revision):
    root = Path(os.environ.get('ANTISOCIAL_BUILD_ROOT', '.'))
    sdk = Path(os.environ.get('ANDROID_HOME', root / 'android-sdk'))
    # Match scripts/bootstrap.py. A hosted image can install multiple SDKs and
    # newer apksigner releases can change the certificate report format.
    tool = sdk / 'build-tools/36.0.0'
    require(all((tool / name).is_file() for name in ('aapt2', 'apksigner')),
            'Set ANDROID_HOME to an SDK with Android Build Tools 36.0.0')
    signer = subprocess.check_output([tool / 'apksigner', 'verify', '--print-certs', apk], text=True)
    fingerprints = re.findall(r'Signer #\d+ certificate SHA-256 digest: (\w+)', signer)
    require(fingerprints, 'Missing signer fingerprint in apksigner output')
    require(fingerprints == [SIGNER], 'APK signing identity changed')
    info = subprocess.check_output([tool / 'aapt2', 'dump', 'badging', apk], text=True)
    require("package: name='app.antisocial.android'" in info and 'application-debuggable' not in info
            and f"versionCode='{code}'" in info and f"versionName='{tag[1:]}'" in info,
            'Android package, version or build type does not match')
    with zipfile.ZipFile(apk) as archive:
        stamp = archive.read('META-INF/version-control-info.textproto').decode()
        require(re.fullmatch('[a-f0-9]{40}', revision) and f'revision: "{revision}"' in stamp,
                'APK revision differs from the release tag')


def versioned_apk(assets, tag):
    names = [n for n in assets if n.lower().endswith('.apk') and n != ALIAS]
    require(len(names) == 1 and names[0].startswith(f'anti-social-{tag[1:]}-')
            and re.fullmatch(r'anti-social-[\w.-]+\.apk', names[0])
            and 'debug' not in names[0].lower() and assets[names[0]]['state'] == 'uploaded',
            'Expected a single uploaded versioned release APK')
    return names[0]


def obtainium_url(repo, release):
    alias = next((a for a in release['assets'] if a['name'] == ALIAS), None)
    require(alias and isinstance(alias.get('id'), int) and alias['id'] > 0, 'Missing APK asset ID')
    url = f"https://api.github.com/repos/{repo}/releases/assets/{alias['id']}"
    require(alias.get('url') == url, 'Wrong API download URL')
    return url


def release_assets(repo, tag, latest, feed, expected_hash=None):
    # Obtainium's GitHub source enumerates releases independently of /latest.
    eligible = next((r for r in feed if not r['draft'] and not r['prerelease']
                     and any(a['name'].endswith('.apk') for a in r['assets'])), None)
    require(eligible, 'No stable APK in GitHub release list')
    prefix = f'https://github.com/{repo}/releases/download/{tag}/'
    for release in (latest, eligible):
        require(release['tag_name'] == tag and release['id'] == latest['id']
                and not release['draft'] and not release['prerelease'],
                f"Expected {tag}, Latest is {latest['tag_name']}, list starts at {eligible['tag_name']}")
        assets = {a['name']: a for a in release['assets']}
        original = versioned_apk(assets, tag)
        required = [ALIAS, original, f'anti-social-{tag[1:]}-source.zip', 'SHA256SUMS']
        for name in required:
            a = assets.get(name)
            require(a and a['state'] == 'uploaded' and a['size'] > 0
                    and a['browser_download_url'] == prefix + name
                    and re.fullmatch('sha256:[0-9a-f]{64}', a.get('digest') or ''),
                    f'Missing or invalid public asset {name}')
        require(len(assets) == len(release['assets']), 'Duplicate asset name')
        identity = {n: (assets[n]['digest'][7:], assets[n]['size']) for n in required}
        require(identity[ALIAS] == identity[original], 'The two APKs differ')
        if expected_hash:
            require(identity[ALIAS][0] == expected_hash, 'Public APK differs from the tested APK')
        if release is latest:
            result = identity
        require(identity == result, 'Latest and the release list disagree on assets')
    require(obtainium_url(repo, latest) == obtainium_url(repo, eligible), 'APK asset ID changed')
    return result


def download(url, path, limit, redirect=None):
    # Ignore user curl configuration. Browser links must always work anonymously.
    headers = path.with_suffix('.headers')
    accept = ['-H', 'Accept: application/octet-stream'] if url.startswith('https://api.github.com/') else []
    args = ['curl', '-q', '--proto', '=https', '--proto-redir', '=https',
            '-fsSL', '--retry', '2', '--connect-timeout', '15', '--max-time', '240',
            '--max-filesize', str(limit), *accept, '-D', headers, '-o', path,
            '-w', '%{http_code}', url]
    try:
        status = subprocess.check_output(args)
    except subprocess.CalledProcessError as error:
        # Shared Actions runners can exhaust the anonymous API allowance.
        # Only retry this repository's asset API on a confirmed quota response.
        token = os.environ.get('GH_TOKEN')
        if not (os.environ.get('GITHUB_ACTIONS') == 'true' and token
                and re.fullmatch(r'https://api\.github\.com/repos/' + re.escape(REPO)
                                 + r'/releases/assets/[0-9]+', url)
                and error.output in (b'403', b'429') and headers.is_file()
                and re.search(rb'^x-ratelimit-remaining:[ \t]*0[ \t]*\r?$', headers.read_bytes(), re.I | re.M)):
            raise
        print('Anonymous API quota reached. Verifying the asset API with Actions read access.', flush=True)
        # Keep the token out of argv. Curl strips Authorization on cross-origin redirects.
        status = subprocess.check_output([*args, '-H', '@-'], input=f'Authorization: Bearer {token}\n'.encode())
    require(status == b'200', 'Incomplete public download')
    if redirect:
        match = re.search(r'^location:[ \t]*(.+)$', headers.read_text(encoding='latin1'), re.I | re.M)
        require(match and match[1].strip() == redirect, 'Permanent link redirects to a different release')


def metadata(repo, suffix):
    endpoint = f'repos/{repo}/{suffix}'
    # A shared runner can exhaust the anonymous API quota.
    raw = subprocess.run(['curl', '-q', '--proto', '=https', '-sS', '--connect-timeout', '10',
                          '--max-time', '40', '--max-filesize', '16777216', '-w', '\n%{http_code}',
                          'https://api.github.com/' + endpoint], capture_output=True, check=True)
    body, _, status = raw.stdout.rpartition(b'\n')
    if status in (b'403', b'429') and b'rate limit' in body.lower():
        print('Anonymous API quota reached. Using GitHub CLI for release metadata.', flush=True)
        body = subprocess.check_output([os.environ.get('GH_CLI', 'gh'), 'api', endpoint], timeout=45)
    else:
        require(status == b'200', f'GitHub metadata returned HTTP {status.decode()}')
    return json.loads(body)


def verify(repo, tag, code, expected_hash=None, scratch=None):
    require(re.fullmatch(r'[\w.-]+/[\w.-]+', repo) and re.fullmatch(r'v\d+\.\d+\.\d+', tag),
            'Invalid repository or tag')
    base = f'https://github.com/{repo}/releases/'
    url = base + 'latest/download/' + ALIAS
    direct = base + f'download/{tag}/'
    with tempfile.TemporaryDirectory(dir=scratch) as directory:
        apk = Path(directory) / ALIAS
        sums = Path(directory) / 'SHA256SUMS'
        for delay in (0, 5, 15, 30, 60):
            time.sleep(delay)
            try:
                latest = metadata(repo, 'releases/latest')
                files = release_assets(repo, tag, latest,
                                       metadata(repo, 'releases?per_page=100'), expected_hash)
                revision = metadata(repo, 'commits/' + tag)['sha']
                download(direct + sums.name, sums, 16384)
                require((digest(sums), sums.stat().st_size) == files[sums.name], 'Bad checksum file')
                expected = sorted(f'{sha}  {n}' for n, (sha, _) in files.items() if n != sums.name)
                require(sorted(sums.read_text().splitlines()) == expected, 'Public checksums differ')
                for remote, redirect in [(url, direct + ALIAS), (obtainium_url(repo, latest), None)]:
                    download(remote, apk, files[ALIAS][1], redirect)
                    require((digest(apk), apk.stat().st_size) == files[ALIAS], 'Wrong APK bytes')
                break
            except (ValueError, KeyError, subprocess.SubprocessError) as exc:
                print(f'Public release check failed: {exc}', flush=True)
                if delay == 60:
                    raise
        android_identity(apk, tag, code, revision)
        print(f'Verified {tag} ({code}) at {revision}, Android SHA-256 {files[ALIAS][0]}')
        print(url)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--repo', default=REPO)
    parser.add_argument('--tag', help='Require this release in addition to the checked-out Android version')
    args = parser.parse_args()
    tag, code = version(Path(CONFIG).read_text())
    require(not args.tag or args.tag == tag, 'Release tag differs from Android version')
    verify(args.repo, tag, code)
