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

if "traefik" in services:
    proxy = services["traefik"]
    bindings = [(port.get("target"), str(port.get("published"))) for port in proxy.get("ports", [])]
    require(bindings == [(8081, "8081")], "Perfil proxy deve publicar somente HTTP em 8081")
    require({volume["target"] for volume in proxy.get("volumes", [])}
            == {"/etc/traefik/traefik.yaml", "/etc/traefik/dynamic"},
            "Perfil proxy deve montar somente as configurações do Traefik")
    require("proxy" in proxy["profiles"] and "proxy" in services["backend"]["profiles"], "Perfil proxy ausente")
    require(not services["backend"].get("ports"), "Back-end publicado no perfil proxy")
    require(services["backend"]["environment"].get("SERVER_REQUEST_HEADER_FORWARDED_STRATEGY") == "none",
            "Back-end não deve interpretar forwarded headers no perfil proxy")
    require("docflow-network" in proxy["networks"], "Traefik fora da rede do projeto")
    require(proxy["user"] == "10002:10002" and proxy["read_only"], "Privilégios do Traefik incorretos")
    require("ALL" in proxy["cap_drop"], "Capabilities do Traefik devem ser removidas")
    require(proxy.get("healthcheck") and proxy.get("mem_limit"), "Healthcheck ou limite do Traefik ausente")
    require(all(volume.get("read_only") for volume in proxy.get("volumes", [])), "Bind mount gravável no Traefik")
    require(all("docker.sock" not in volume.get("source", "") for volume in proxy.get("volumes", [])),
            "Socket Docker proibido no Traefik")
