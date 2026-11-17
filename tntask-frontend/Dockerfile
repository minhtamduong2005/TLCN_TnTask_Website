# syntax=docker/dockerfile:1
# Build context = GỐC REPO (cần deploy/nginx/nginx.conf):
#   docker build -f tntask-frontend/Dockerfile -t tntask-frontend .
# Frontend dùng đường dẫn tương đối (/api/v1) nên không bake URL API.
FROM node:20-alpine AS build
WORKDIR /app
COPY tntask-frontend/package.json tntask-frontend/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY tntask-frontend/ .
# Client ID Google là giá trị công khai, được nướng vào bundle lúc build (Vite chỉ đọc lúc build).
ARG VITE_GOOGLE_CLIENT_ID=
ENV VITE_GOOGLE_CLIENT_ID=$VITE_GOOGLE_CLIENT_ID
RUN npm run build

FROM nginx:alpine
COPY deploy/nginx/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
