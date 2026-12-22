/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        // ================================================================
        // THE B9 LOUNGE design system — "Midnight Brass" palette.
        // Deep ink-charcoal base, layered warm-charcoal surfaces, a graded
        // champagne-brass accent and a muted botanical/jewel family for
        // semantic states. Every existing b9-* key is preserved, new
        // shades (bgDeep, surface3, ink, accent, jewel*) are additive.
        // ================================================================
        b9: {
          // Surfaces (dark → light)
          bg: '#0E1014',
          bgDeep: '#090A0D',
          surface: '#16191F',
          surface2: '#1E222A',
          surface3: '#272C36',
          border: '#2F3542',
          borderSoft: '#232833',

          // Ink
          ivory: '#F5EFE3',
          muted: '#9BA1AE',
          faint: '#6B7280',

          // Brass / champagne accent family
          gold: '#D4A35F',
          goldSoft: '#E8C48A',
          goldDeep: '#A97A3C',
          accent: '#D4A35F',

          // Brand secondary tones
          olive: '#2A3B33',
          burgundy: '#8E3F47',

          // Semantic
          success: '#46B389',
          warning: '#E0A34A',
          error: '#E26D6D',
          info: '#6FA8DC',

          // Jewel accents used by charts, statuses and badges
          violet: '#9A86E0',
          teal: '#57B6AC',
          rose: '#D97B9B',
          sky: '#6FA8DC',
          copper: '#C9835A',
        },
      },
      fontFamily: {
        display: ['"Cormorant Garamond"', '"Playfair Display"', 'Georgia', '"Times New Roman"', 'serif'],
        sans: ['Inter', 'system-ui', '-apple-system', '"Segoe UI"', 'Roboto', 'sans-serif'],
      },
      fontSize: {
        '2xs': ['10px', { lineHeight: '14px' }],
      },
      boxShadow: {
        card: '0 1px 1px rgba(0,0,0,0.45), 0 10px 30px -12px rgba(0,0,0,0.55), inset 0 1px 0 rgba(255,255,255,0.03)',
        cardHover: '0 2px 4px rgba(0,0,0,0.4), 0 18px 42px -16px rgba(0,0,0,0.65), inset 0 1px 0 rgba(255,255,255,0.05)',
        glow: '0 0 0 1px rgba(212,163,95,0.25), 0 8px 28px -10px rgba(212,163,95,0.35)',
        pop: '0 12px 40px -8px rgba(0,0,0,0.7), 0 0 0 1px rgba(255,255,255,0.04)',
      },
      borderRadius: {
        xl: '0.875rem',
        '2xl': '1.125rem',
      },
      backgroundImage: {
        'b9-radial':
          'radial-gradient(circle at 22% 18%, rgba(212,163,95,0.16), transparent 46%), radial-gradient(circle at 82% 86%, rgba(42,59,51,0.55), transparent 55%)',
        'b9-gold-grad':
          'linear-gradient(135deg, #E8C48A 0%, #D4A35F 46%, #A97A3C 100%)',
        'b9-gold-soft':
          'linear-gradient(135deg, rgba(232,196,138,0.18) 0%, rgba(212,163,95,0.08) 100%)',
        'b9-sheen':
          'linear-gradient(180deg, rgba(255,255,255,0.045) 0%, rgba(255,255,255,0) 42%)',
        'b9-sidebar':
          'linear-gradient(180deg, #14171D 0%, #101318 55%, #0C0E12 100%)',
      },
      keyframes: {
        'b9-fade-in': {
          '0%': { opacity: '0' },
          '100%': { opacity: '1' },
        },
        'b9-rise-in': {
          '0%': { opacity: '0', transform: 'translateY(8px) scale(0.985)' },
          '100%': { opacity: '1', transform: 'translateY(0) scale(1)' },
        },
        'b9-toast-in': {
          '0%': { opacity: '0', transform: 'translateX(16px) scale(0.97)' },
          '100%': { opacity: '1', transform: 'translateX(0) scale(1)' },
        },
        'b9-slide-down': {
          '0%': { opacity: '0', transform: 'translateY(-6px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
        'b9-shimmer': {
          '0%': { backgroundPosition: '-480px 0' },
          '100%': { backgroundPosition: '480px 0' },
        },
        'b9-pulse-soft': {
          '0%, 100%': { opacity: '1' },
          '50%': { opacity: '0.55' },
        },
      },
      animation: {
        'b9-fade-in': 'b9-fade-in 180ms ease-out both',
        'b9-rise-in': 'b9-rise-in 260ms cubic-bezier(0.22, 1, 0.36, 1) both',
        'b9-toast-in': 'b9-toast-in 240ms cubic-bezier(0.22, 1, 0.36, 1) both',
        'b9-slide-down': 'b9-slide-down 160ms ease-out both',
        'b9-shimmer': 'b9-shimmer 1.4s linear infinite',
        'b9-pulse-soft': 'b9-pulse-soft 2.2s ease-in-out infinite',
      },
      transitionTimingFunction: {
        'b9-out': 'cubic-bezier(0.22, 1, 0.36, 1)',
      },
    },
  },
  plugins: [],
};
