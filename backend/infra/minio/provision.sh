#!/bin/sh
set -eu
umask 077

bucket="$DOCFLOW_STORAGE_BUCKET"
user="$DOCFLOW_STORAGE_ACCESS_KEY"
if [ "$user" = "$MINIO_ROOT_USER" ] || [ "$DOCFLOW_STORAGE_SECRET_KEY" = "$MINIO_ROOT_PASSWORD" ]; then
    echo "Storage and administrator credentials must be distinct" >&2
    exit 1
fi
case "$bucket" in
    *[!a-z0-9-]*|-*|*-) echo "Invalid private bucket name" >&2; exit 1 ;;
esac
if [ "${#bucket}" -lt 3 ] || [ "${#bucket}" -gt 63 ]; then
    exit 1
fi

attempt=0
until mc alias set local http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null 2>&1 &&
      mc admin info local >/dev/null 2>&1; do
    attempt=$((attempt + 1))
    if [ "$attempt" -ge 30 ]; then
        echo "MinIO did not become ready" >&2
        exit 1
    fi
    sleep 2
done

mc mb --ignore-existing "local/$bucket"
mc anonymous set none "local/$bucket"
cat > /tmp/storage-policy.json <<EOF
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Action": ["s3:PutObject", "s3:GetObject", "s3:DeleteObject"],
    "Resource": "arn:aws:s3:::$bucket/tenants/*"
  }]
}
EOF
mc admin policy create local docflow-storage /tmp/storage-policy.json
mc admin user add local "$user" "$DOCFLOW_STORAGE_SECRET_KEY" >/dev/null 2>&1 || {
    echo "Failed to configure storage user" >&2
    exit 1
}
mc admin policy attach local docflow-storage --user "$user"
