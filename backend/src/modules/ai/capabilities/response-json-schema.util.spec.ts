import { z } from 'zod';
import { toResponseJsonSchema } from './response-json-schema.util';

describe('toResponseJsonSchema', () => {
  it('keeps the structure and item counts and drops what Gemini models may reject', () => {
    const schema = z.object({
      days: z.array(z.object({ day: z.number().int().positive() })).length(3),
      note: z.string().min(1).nullish(),
      // A field named like a keyword that is dropped elsewhere.
      pattern: z.string().regex(/^a$/),
    });

    expect(toResponseJsonSchema(schema)).toEqual({
      type: 'object',
      properties: {
        days: {
          type: 'array',
          minItems: 3,
          maxItems: 3,
          items: { type: 'object', properties: { day: { type: 'integer' } }, required: ['day'] },
        },
        note: { anyOf: [{ type: 'string' }, { type: 'null' }] },
        pattern: { type: 'string' },
      },
      required: ['days', 'pattern'],
    });
  });
});
