import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const jsFiles = readdirSync('dist/assets').filter((f) => f.endsWith('.js'));
const js = jsFiles.map((f) => readFileSync(join('dist/assets', f), 'utf8')).join('\n');

const markers = [
  ['Landing: hero text', 'Build better habits'],
  ['Landing: CTA', 'Get Started'],
  ['Dashboard: welcome header', 'Welcome back'],
  ['Dashboard: daily tracking progress', "Today's progress"],
  ['Tracking: past-date picker', 'Tracking date'],
  ['Tracking: completed section', 'Completed ('],
  ['Tracking: pending section', 'Pending ('],
  ['Habits page: habits list', 'My Habits'],
  ['Habits page: search input', 'Search habits'],
  ['Habits page: add modal', 'Create a new habit'],
  ['Habits page: category management', 'Manage categories'],
  ['Habits data: empty filter state', 'No habits match your filters'],
  ['Calendar page', 'Calendar'],
  ['Analytics page', 'Analytics'],
  ['Goals page', 'Goals'],
  ['Achievements page: real unlock data', 'Recently unlocked'],
  ['Notification center: real inbox', 'Notification center'],
  ['Header bell: inbox link', 'Open notification center'],
  ['Reminders page: server-side delivery', 'Server-side delivery'],
  ['Settings page: optional browser alerts', 'Browser alerts (optional)'],
  ['Settings page: appearance', 'Appearance'],
  ['Settings page: day mode', 'Day mode'],
  ['Settings page: night mode', 'Night mode'],
  ['NotFound page', 'Page not found'],
  ['Sidebar: brand', 'HabitFlow'],
  ['Footer: CTA', 'Ready to build better habits?'],
];

let missing = 0;
for (const [name, marker] of markers) {
  const found = js.includes(marker);
  if (!found) missing++;
  console.log((found ? 'OK   ' : 'MISS ') + name + ' ("' + marker + '")');
}
console.log(`\nMissing: ${missing}`);
