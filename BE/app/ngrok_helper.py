import json
import subprocess
import sys
import time
import urllib.request


def get_https_tunnel_url() -> str:
    try:
        with urllib.request.urlopen("http://127.0.0.1:4040/api/tunnels", timeout=2) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        for tunnel in data.get("tunnels", []):
            url = tunnel.get("public_url", "")
            if url.startswith("https://"):
                return url
    except Exception:
        pass
    return ""


def main() -> int:
    url = get_https_tunnel_url()
    if not url:
        print("  Dang mo cua so ngrok...")
        subprocess.Popen(["cmd", "/c", "start", "ngrok http 8000", "cmd", "/k", "ngrok http 8000"])
        for _ in range(10):
            time.sleep(1)
            url = get_https_tunnel_url()
            if url:
                break

    if url:
        print(f"  Webhook URL (dan vao Lalamove): {url}/webhooks/shipper")
    else:
        print("  Chua lay duoc link ngrok tu dong. Hay xem link https://... o cua so ngrok vua mo va them /webhooks/shipper")
    return 0


if __name__ == "__main__":
    sys.exit(main())
