FROM python:3.12-slim
WORKDIR /service
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && useradd --uid 12001 --create-home astra && mkdir /data && chown astra /data
COPY service.py managed.py settlement.py .
COPY templates templates
USER astra
ENV ASTRA_DB=/data/accounts.db
EXPOSE 8080
CMD ["gunicorn","-b","0.0.0.0:8080","--workers","1","--threads","4","--timeout","45","service:app"]
