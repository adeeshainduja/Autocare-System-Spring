/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        brand: {
          navy: '#0B1849',
          charcoal: '#4A4A4A',
          canvas: '#F6F7F9',
          blue: '#2563EB',
        }
      }
    },
  },
  plugins: [],
}
