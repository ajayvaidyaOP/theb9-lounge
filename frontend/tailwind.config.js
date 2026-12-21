/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        // THE B9 LOUNGE design system
        b9: {
          bg: '#17191D',
          surface: '#202329',
          surface2: '#282C33',
          border: '#33383F',
          gold: '#C49A56',
          goldSoft: '#D9B577',
          ivory: '#F0E8DA',
          olive: '#26352F',
          burgundy: '#873F43',
          muted: '#A6A6A6',
          success: '#3D9B75',
          warning: '#D69B42',
          error: '#D45B5B',
        },
      },
      fontFamily: {
        display: ['"Cormorant Garamond"', 'Georgia', 'serif'],
        sans: ['Inter', 'system-ui', '-apple-system', 'Segoe UI', 'sans-serif'],
      },
      boxShadow: {
        card: '0 1px 2px rgba(0,0,0,0.4), 0 8px 24px rgba(0,0,0,0.25)',
      },
      borderRadius: {
        xl: '0.875rem',
        '2xl': '1.125rem',
      },
    },
  },
  plugins: [],
};
