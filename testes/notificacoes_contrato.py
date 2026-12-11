"""A prévia deve usar somente o gesto nativo do Android para notificações."""
import sys
from pathlib import Path

BASE = Path("app/src/main")
RESTRITOS = (
    "AccessibilityService", "BIND_ACCESSIBILITY_SERVICE",
    "NotificationListenerService", "BIND_NOTIFICATION_LISTENER_SERVICE",
    "READ_SMS", "RECEIVE_SMS",
)

def testar_manifesto(manifesto):
    for termo in RESTRITOS:
        assert termo not in manifesto, f"Acesso sensível inesperado: {termo}"

if __name__ == "__main__":
    manifesto = Path(sys.argv[1]) if len(sys.argv) > 1 else BASE / "AndroidManifest.xml"
    testar_manifesto(manifesto.read_text(encoding="utf-8"))
    print("Manifesto sem serviço de acessibilidade, acesso às notificações ou SMS.")
