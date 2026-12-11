# Baut die PWA und liefert sie über Caddy aus. Caddy ist zugleich Reverse Proxy zum Backend.
FROM node:25-alpine AS build
WORKDIR /src
RUN corepack enable
COPY package.json pnpm-lock.yaml ./
RUN pnpm install --frozen-lockfile
COPY . .
RUN pnpm build

FROM caddy:2-alpine
COPY --from=build /src/dist /srv
