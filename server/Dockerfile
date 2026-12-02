FROM node:20-alpine
WORKDIR /app
COPY package.json index.js ./
ENV PORT=8080 TRUST_PROXY=1
EXPOSE 8080
USER node
CMD ["node", "index.js"]
