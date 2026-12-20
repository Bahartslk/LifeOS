import { z, ZodType } from 'zod';

/** The keywords every model in the Gemini chain accepts; text patterns, lengths and number limits are left to the Zod check. */
const SUPPORTED_KEYWORDS = [
  'type',
  'properties',
  'items',
  'required',
  'anyOf',
  'minItems',
  'maxItems',
];

/**
 * A capability's `outputSchema` as the JSON Schema a provider can hold the
 * model to while it writes, e.g. an exact number of array items. It doesn't
 * replace `parseAndValidateStructuredResponse`: refinements and the left-out
 * keywords are only checked there.
 */
export function toResponseJsonSchema(schema: ZodType): Record<string, unknown> {
  return simplify(z.toJSONSchema(schema) as Record<string, unknown>);
}

function simplify(node: Record<string, unknown>): Record<string, unknown> {
  return Object.fromEntries(
    Object.entries(node)
      .filter(([keyword]) => SUPPORTED_KEYWORDS.includes(keyword))
      .map(([keyword, value]) => [keyword, simplifyValue(keyword, value)]),
  );
}

function simplifyValue(keyword: string, value: unknown): unknown {
  if (keyword === 'properties') {
    return Object.fromEntries(
      Object.entries(value as Record<string, Record<string, unknown>>).map(([name, property]) => [
        name,
        simplify(property),
      ]),
    );
  }
  if (keyword === 'anyOf') {
    return (value as Record<string, unknown>[]).map(simplify);
  }
  return keyword === 'items' ? simplify(value as Record<string, unknown>) : value;
}
