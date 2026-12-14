"""Trigger the private Render hook, then verify the exact public revision."""
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request


def main():
    hook = os.environ.get("RENDER_DEPLOY_HOOK", "")
    public = os.environ.get("QORGAU_PUBLIC_URL", "").rstrip("/")
    revision = os.environ["GITHUB_SHA"]
    parsed = urllib.parse.urlsplit(hook)
    if parsed.scheme != "https" or parsed.netloc != "api.render.com" or not parsed.path.startswith("/deploy/"):
        raise SystemExit("Configure the RENDER_DEPLOY_HOOK repository secret.")
    if not public.startswith("https://"):
        raise SystemExit("Configure the QORGAU_PUBLIC_URL repository variable.")
    query = urllib.parse.parse_qsl(parsed.query) + [("ref", revision)]
    url = urllib.parse.urlunsplit(parsed._replace(query=urllib.parse.urlencode(query)))
    try:
        with urllib.request.urlopen(urllib.request.Request(url, method="POST"), timeout=30) as response:
            if response.status not in (200, 201, 202):
                raise SystemExit("Render did not accept the deployment.")
    except (urllib.error.URLError, TimeoutError):
        # Exception strings can contain the private hook. Do not print them.
        raise SystemExit("Render deployment request failed.") from None
    print("Render accepted the verified revision; waiting for public health.")
    deadline = time.monotonic() + 720
    while time.monotonic() < deadline:
        try:
            with urllib.request.urlopen(public + "/actuator/health", timeout=20) as response:
                health = json.load(response)
            with urllib.request.urlopen(public + "/actuator/info", timeout=20) as response:
                info = json.load(response)
            if health.get("status") == "UP" and info.get("app", {}).get("revision") == revision:
                print("Public health is UP and the deployed revision matches this commit.")
                return
        except (OSError, ValueError, TimeoutError):
            pass
        time.sleep(15)
    raise SystemExit("Public server did not report the verified revision before the timeout.")


if __name__ == "__main__":
    main()
