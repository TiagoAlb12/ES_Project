#!/bin/bash

# Script to generate self-signed SSL certificates for NGINX

CERT_DIR="./ssl-certs"
DOMAIN=#preencher com o dominio correto

echo "Creating SSL certificate directory at $CERT_DIR..."
mkdir -p $CERT_DIR

echo "Generating self-signed SSL certificate for $DOMAIN..."

openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
  -keyout $CERT_DIR/nginx-selfsigned.key \
  -out $CERT_DIR/nginx-selfsigned.crt \
  -subj "/C=PT/ST=Aveiro/L=Aveiro/O=VPMS/OU=IT/CN=$DOMAIN" \
  -addext "subjectAltName=DNS:$DOMAIN,DNS:localhost,DNS:*.ua.pt"

echo "Generating Diffie-Hellman parameters (this may take a while)..."
openssl dhparam -out $CERT_DIR/dhparam.pem 2048

echo "Setting proper permissions..."
chmod 600 $CERT_DIR/nginx-selfsigned.key
chmod 644 $CERT_DIR/nginx-selfsigned.crt
chmod 644 $CERT_DIR/dhparam.pem

ls -lh $CERT_DIR