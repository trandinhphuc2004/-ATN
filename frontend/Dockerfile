# ---------- Build ----------
FROM node:20-alpine AS build
WORKDIR /app
ENV NG_CLI_ANALYTICS=false
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
# Trong Docker, frontend goi API qua nginx cung origin (/api) thay vi http://localhost:8888/api
RUN cp src/environments/environment.prod.ts src/environments/environment.ts \
 && npx ng build --configuration production

# ---------- Serve ----------
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/chemlab-frontend/browser /usr/share/nginx/html
EXPOSE 80
