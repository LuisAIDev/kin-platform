# ============================================================
# KIN Medical — Frontend (Next.js 16)
#
# Build on-premise: la URL interna del backend se hornea en los
# rewrites de Next.js (next.config.ts los evalúa en BUILD-TIME).
# En el compose se pasa NEXT_PUBLIC_API_URL=http://kin-backend:8080/api/v1.
# ============================================================
FROM node:20-alpine AS deps
WORKDIR /app
COPY package*.json ./
RUN npm ci

FROM node:20-alpine AS build
WORKDIR /app
COPY --from=deps /app/node_modules ./node_modules
COPY . .
ARG NEXT_PUBLIC_API_URL=http://kin-backend:8080/api/v1
ENV NEXT_PUBLIC_API_URL=$NEXT_PUBLIC_API_URL
ENV NEXT_TELEMETRY_DISABLED=1
RUN npm run build

FROM node:20-alpine AS runner
WORKDIR /app
ENV NODE_ENV=production
ENV NEXT_TELEMETRY_DISABLED=1

COPY --from=build /app/.next ./.next
COPY --from=build /app/public ./public
COPY --from=build /app/package.json ./
COPY --from=build /app/package-lock.json ./
COPY --from=build /app/next.config.ts ./
COPY --from=build /app/node_modules ./node_modules

# Usuario no-root (seguridad on-premise).
USER node

EXPOSE 3001

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:3001/ || exit 1

CMD ["npm", "start"]
