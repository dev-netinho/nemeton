FROM python:3.13-alpine

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

RUN apk add --no-cache tzdata \
    && pip install --no-cache-dir "PyMySQL==1.1.1" \
    && addgroup -g 1000 nemeton \
    && adduser -u 1000 -G nemeton -D -H nemeton

WORKDIR /app
COPY mercadopago.py /app/mercadopago.py
COPY server.py /app/server.py

USER 1000:1000
EXPOSE 8090

HEALTHCHECK --interval=20s --timeout=4s --start-period=10s --retries=3 \
  CMD ["python3", "-c", "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8090/api/health', timeout=3)"]

CMD ["python3", "/app/server.py"]
