FROM node:22-alpine

WORKDIR /app
COPY package.json ./
COPY src ./src

ENV NODE_ENV=production
ENV PORT=8787
ENV HOOKBELL_DATA_DIR=/data

VOLUME ["/data"]
EXPOSE 8787

CMD ["node", "src/index.js"]
