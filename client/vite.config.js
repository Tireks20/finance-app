import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Усі запити /api проксуються на Spring Boot (порт 8080)
export default defineConfig({
  plugins: [react()],
  server: { port: 3000, proxy: { '/api': 'http://localhost:8080' } },
});
