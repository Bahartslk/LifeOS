import { containsTurkish } from './turkish-search.util';

describe('containsTurkish', () => {
  it.each([
    ['İSTANBUL gezisi', 'istanbul'],
    ['istanbul gezisi', 'İSTANBUL'],
    ['IŞIK faturası', 'ışık'],
    ['ışık faturası', 'IŞIK'],
    ['ÇÖP ĞÜŞ', 'çöp ğüş'],
    ['ISTANBUL', 'istanbul'],
    ['WIFI şifresi', 'wifi'],
    ['Sunum hazırlığı', 'HAZIRLIĞI'],
    ['I\u0307zmir', 'izmir'], // "İ" typed as "I" plus a combining dot
  ])('%s contains %s', (text, search) => {
    expect(containsTurkish(text, search)).toBe(true);
  });

  it.each([
    ['sınır', 'sinir'],
    ['kır', 'kir'],
    ['istanbul', 'ıstanbul'],
    ['Alışveriş', 'market'],
  ])('%s does not contain %s', (text, search) => {
    expect(containsTurkish(text, search)).toBe(false);
  });
});
