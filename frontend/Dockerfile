# Build the Angular app, serve the static bundle with nginx.
FROM node:20-alpine AS build
WORKDIR /app
COPY package.json ./
RUN npm install
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
# Angular's application builder outputs to dist/<name>/browser
COPY --from=build /app/dist/sahajsetu/browser /usr/share/nginx/html
EXPOSE 80
