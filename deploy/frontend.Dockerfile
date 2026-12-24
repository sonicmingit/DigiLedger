# 依赖清单阶段：发版脚本每次都会改 package.json / package-lock.json 里的 version 字段，
# 若直接 COPY，会使下面的 npm ci 缓存层每次发版都失效、重新下载全部依赖。
# 这里先把 version 归一化，让依赖层只在依赖真正变化时才重建。
FROM node:22-alpine AS manifest
WORKDIR /m
COPY frontend/package.json frontend/package-lock.json ./
RUN node -e "const fs=require('fs');for(const f of ['package.json','package-lock.json']){const j=JSON.parse(fs.readFileSync(f,'utf8'));j.version='0.0.0';if(j.packages&&j.packages[''])j.packages[''].version='0.0.0';fs.writeFileSync(f,JSON.stringify(j))}"

FROM node:22-alpine AS build
WORKDIR /app
COPY --from=manifest /m/package.json /m/package-lock.json ./
# 缓存挂载保留 npm 下载缓存：即使依赖变化，也只下载变化的包。
RUN --mount=type=cache,target=/root/.npm \
    npm ci --no-audit --no-fund --prefer-offline
COPY frontend/ ./
# VERSION 每次发版都会变，放在 npm ci 之后，避免使依赖层缓存失效。
COPY VERSION /VERSION
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /app/dist/ /usr/share/nginx/html/
COPY deploy/nginx.conf.template /etc/nginx/templates/default.conf.template
EXPOSE 80
