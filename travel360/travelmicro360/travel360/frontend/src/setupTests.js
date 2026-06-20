// jest-dom adds custom matchers like toBeInTheDocument(); CRA auto-loads this file.
import '@testing-library/jest-dom';

// jsdom has no ResizeObserver; recharts' ResponsiveContainer needs it.
global.ResizeObserver = class {
  observe() {}
  unobserve() {}
  disconnect() {}
};
