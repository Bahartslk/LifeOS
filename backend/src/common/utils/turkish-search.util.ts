/**
 * Case-insensitive "contains" for Turkish text, kept in code rather than in
 * SQL so it doesn't depend on the database's locale. Upper-case "I" is "ı" in
 * Turkish and "i" elsewhere, so a match under either reading counts: "ışık"
 * finds "IŞIK", "istanbul" finds "İSTANBUL", and "wifi" finds "WIFI". Lower-case
 * "ı" and "i" stay different letters.
 */
export function containsTurkish(text: string, search: string): boolean {
  return [foldTurkish, foldEnglish].some((fold) => fold(text).includes(fold(search)));
}

function foldTurkish(text: string): string {
  return text.normalize('NFC').toLocaleLowerCase('tr');
}

function foldEnglish(text: string): string {
  // A plain toLowerCase() turns "İ" into "i" plus a combining dot.
  return text.normalize('NFC').replace(/İ/g, 'i').toLowerCase();
}
