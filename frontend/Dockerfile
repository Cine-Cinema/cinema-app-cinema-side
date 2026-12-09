# ==========================================
# STAGE 1 - BUILD REACT APPLICATION
# ==========================================

FROM node:24-alpine AS builder

WORKDIR /app

COPY package.json package-lock.json ./

RUN npm ci

COPY . .

ENV VITE_API_BASE_URL=""

RUN npm run build


# ==========================================
# STAGE 2 - SERVE REACT USING NGINX
# ==========================================

FROM nginx:stable-alpine

COPY --from=builder /app/dist /usr/share/nginx/html

COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
