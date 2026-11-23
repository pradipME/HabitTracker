import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const css = readdirSync('dist/assets')
  .filter((f) => f.endsWith('.css'))
  .map((f) => readFileSync(join('dist/assets', f), 'utf8'))
  .join('\n');

// Substrings as they appear in the output CSS (prefixed variants are escaped).
const checks = [
  ['text-5xl', 'text-5xl'],
  ['text-6xl (lg:text-7xl hero)', 'text-6xl'],
  ['text-7xl (lg:text-7xl hero)', 'text-7xl'],
  ['ring-ring', 'ring-ring'],
  ['grid-cols-3', 'grid-cols-3'],
  ['placeholder:text-muted', 'placeholder\\:text-muted'],
  ['bg-bg/85 (opacity on var)', 'bg-bg\\/85'],
  ['text-muted', '.text-muted'],
  ['transparent color', '.bg-transparent'],
  ['font-sans', 'font-sans'],
  ['shadow-sm (my token)', '.shadow-sm'],
  ['shadow-lg (my token)', '.shadow-lg'],
  ['border-border', '.border-border'],
  ['bg-backdrop', '.bg-backdrop'],
  ['transition-colors', 'transition-colors'],
  ['backdrop-blur-md', 'backdrop-blur-md'],
  ['animate-spin', 'animate-spin'],
  ['button:disabled rule', 'button:disabled'],
];

let missing = 0;
for (const [name, pattern] of checks) {
  const found = css.includes(pattern);
  if (!found) missing++;
  console.log((found ? 'OK   ' : 'MISS ') + name);
}
console.log(`\nMissing: ${missing}`);
