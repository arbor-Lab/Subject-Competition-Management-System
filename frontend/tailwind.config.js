/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: [
    "./index.html",
    "./src/**/*.{vue,js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        primary: {
          50: 'rgb(var(--ui-primary-50-rgb) / <alpha-value>)',
          100: 'rgb(var(--ui-primary-100-rgb) / <alpha-value>)',
          200: 'rgb(var(--ui-primary-200-rgb) / <alpha-value>)',
          300: 'rgb(var(--ui-primary-300-rgb) / <alpha-value>)',
          400: 'rgb(var(--ui-primary-400-rgb) / <alpha-value>)',
          500: 'rgb(var(--ui-primary-500-rgb) / <alpha-value>)',
          600: 'rgb(var(--ui-primary-rgb) / <alpha-value>)',
          700: 'rgb(var(--ui-primary-700-rgb) / <alpha-value>)',
          800: 'rgb(var(--ui-primary-800-rgb) / <alpha-value>)',
          900: 'rgb(var(--ui-primary-900-rgb) / <alpha-value>)',
          950: 'rgb(var(--ui-primary-950-rgb) / <alpha-value>)',
        },
        azure: { // Keep for compatibility if used elsewhere
          50: '#eff6fc',
          100: '#deecf9',
          200: '#c7e0f4',
          300: '#6ce',
          400: '#50e6ff',
          500: '#5856e9', // Override with new brand color for compatibility
          600: '#4f46e5',
          700: '#4338ca',
          800: '#3730a3',
          900: '#312e81',
        },
        neutral: {
          50: '#f8fafc', // Cooler gray-blue
          100: '#f1f5f9',
          200: '#e2e8f0',
          300: '#cbd5e1',
          400: '#94a3b8',
          500: '#64748b',
          600: '#475569',
          700: '#334155',
          800: '#1e293b',
          900: '#0f172a',
        }
      },
      fontFamily: {
        sans: [
          '-apple-system',
          'BlinkMacSystemFont',
          '"PingFang SC"',
          '"Hiragino Sans GB"',
          '"Microsoft YaHei"',
          '"Inter"',
          '"Segoe UI"',
          'Roboto',
          '"Helvetica Neue"',
          'sans-serif',
        ],
        mono: [
          'ui-monospace',
          '"SF Mono"',
          'Menlo',
          'Consolas',
          'monospace',
        ],
      },
      boxShadow: {
        'subtle': '0 4px 6px -1px rgba(0, 0, 0, 0.05), 0 2px 4px -1px rgba(0, 0, 0, 0.03)',
        'card': '0 10px 15px -3px rgba(0, 0, 0, 0.05), 0 4px 6px -2px rgba(0, 0, 0, 0.025)',
        'hover': '0 20px 25px -5px rgba(0, 0, 0, 0.1), 0 10px 10px -5px rgba(0, 0, 0, 0.04)',
        'glow': '0 0 15px var(--ui-primary-shadow)',
      },
      borderRadius: {
        'primary': '12px', // Update to 12px for modern rounded look
        'azure': '12px', // fallback
        'xl': '16px',
        '2xl': '20px',
      }
    },
  },
  plugins: [],
}
