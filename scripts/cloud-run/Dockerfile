FROM node:22-alpine
WORKDIR /app
COPY opening-image.js ./
COPY cloud-run/service.js cloud-run/quota.js ./cloud-run/
USER node
CMD ["node", "cloud-run/service.js"]
