import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  base: './',
  plugins: [react()],
  build: {
    outDir: '../app/src/main/assets/remote',
    emptyOutDir: true,
    sourcemap: false,
  },
});
