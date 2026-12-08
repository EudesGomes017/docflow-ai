import json
import sys


def require(condition, message):
    if not condition:
        sys.exit(message)


compose = json.load(sys.stdin)
services = compose["services"]
for name, service in services.items():
    require(service.get("network_mode") != "host", f"{name}: rede host proibida")
    require(not service.get("privileged"), f"{name}: modo privilegiado proibido")
    for port in service.get("ports", []):
        require(port.get("host_ip") == "127.0.0.1", f"{name}: porta fora do loopback")

for name in ("postgres", "backend"):
    require("docflow-network" in services[name]["networks"], f"{name}: rede ausente")
    require(services[name].get("healthcheck"), f"{name}: healthcheck ausente")
    require(services[name].get("mem_limit"), f"{name}: limite de memória ausente")
require(compose["networks"]["docflow-network"]["driver"] == "bridge", "Driver da rede inválido")
require("postgres-data" in compose["volumes"], "Volume persistente ausente")
require("backend" in services["backend"]["profiles"], "Perfil opcional do back-end ausente")
