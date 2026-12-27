# syntax=docker/dockerfile:1
FROM golang:1.25-bookworm@sha256:3b4a11519ad929d1e1d261a12cff056f0c85b735253d7d861346b9c6f8b36437 AS compiler
WORKDIR /src
ENV CGO_ENABLED=0 GOMAXPROCS=2

FROM compiler AS minio-build
ADD --keep-git-dir=true https://github.com/minio/minio.git#9e49d5e7a648f00e26f2246f4dc28e6b07f8c84a .
RUN flags="$(go run buildscripts/gen-ldflags.go)" && \
    go build -trimpath -tags kqueue -ldflags "$flags" -o /minio .

FROM compiler AS mc-build
ADD --keep-git-dir=true https://github.com/minio/mc.git#7394ce0dd2a80935aded936b09fa12cbb3cb8096 .
RUN flags="$(go run buildscripts/gen-ldflags.go)" && \
    go build -trimpath -tags kqueue -ldflags "$flags" -o /mc .

FROM busybox:1.37.0@sha256:5b0da975d434fb4475a57a353c505122dffbe8b066b7414a3a4391e20bc41028 AS runtime
ENV HOME=/tmp

FROM runtime AS server
RUN mkdir /data && chown 10001:10001 /data
COPY --from=minio-build /minio /minio
COPY --from=minio-build /src/LICENSE /LICENSE
USER 10001:10001
ENTRYPOINT ["/minio", "server", "/data"]

FROM runtime AS provision
COPY --from=mc-build /mc /bin/mc
COPY --from=mc-build /src/LICENSE /LICENSE
COPY provision.sh /provision.sh
USER 10001:10001
ENTRYPOINT ["/bin/sh", "/provision.sh"]
