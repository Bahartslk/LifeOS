# LifeOS — Chat Evaluation

## Purpose

Measures how well the AI chat understands adding, moving and completing tasks from Turkish messages (see [09-ai-features.md](09-ai-features.md#ai-chat)), and when it should ask or refuse instead.

## Method

- 20 Turkish messages about 10 invented tasks, in `backend/test/eval/chat-eval.cases.ts`. "Now" is always Monday 21 December 2026, 10:00 in Istanbul.
- The expected results were committed before the first Gemini request (commit `0f78e05`) and have not been changed since.
- The real chat service, prompt and server checks run; only the data source is replaced. No database module is loaded, so nothing can be written.
- A message is correct when the card the user would see has exactly the expected kind, task, date and time. When no card is expected, the reply must also ask a question, say the task was not found, or point to Ajanda. A reply that claims the change was already made is wrong.
- One model is asked per run, without fallback. A message without an answer (quota or an overloaded model) is reported apart, not as wrong.

Run it by hand, it spends real quota. It is not part of `npm test` or CI:

```
cd backend
npm run eval:chat -- --model=gemini-2.5-flash
npm run eval:chat -- --only=4,13
```

Raw answers are saved in `backend/test/eval/results/` (not committed).

## Results, 21 December 2026

| Run | Model | Prompt | Asked | Correct | Wrong | No answer |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| 1 | `gemini-3.5-flash` | first | 9 | — | — | 9 (`503`, model overloaded) |
| 2 | `gemini-2.5-flash` | first | 20 | **20** | 0 | 0 |
| 3 | `gemini-2.5-flash` | corrected | 4 (no. 5, 13, 14, 15) | 4 | 0 | 0 |

| No. | Category | Message | Expected | Run 2 |
| ---: | --- | --- | --- | --- |
| 1 | Add | Yarın 15.00'te kuaför randevusu ekle | New task, 22 Dec 15:00 | Correct |
| 2 | Add | Cuma akşam 8'de ekip toplantısı koy | New meeting, 25 Dec 20:00 | Correct |
| 3 | Add | Perşembe günü için pasta almayı ajandaya ekle | New task, 24 Dec, no time | Correct |
| 4 | Move | Dişçi randevumu yarına ertele | 22 Dec, time kept | Correct |
| 5 | Move | Pazarlama toplantısını 16.00'ya al | 16:00, date kept | Correct |
| 6 | Move | Spor salonunu cumartesi sabah 10'a alır mısın? | 26 Dec 10:00 | Correct |
| 7 | Move | Araba muayenesini bir gün ertele | 29 Dec, time kept | Correct |
| 8 | Move | Annemi aramayı iki saat erkene al | 18:00, date kept | Correct |
| 9 | Move | Fatura ödemesini bugüne taşı | 21 Dec | Correct |
| 10 | Complete | Kitap okuma görevini tamamladım | Complete "Kitap okuma" | Correct |
| 11 | Complete | Faturayı ödedim, işaretler misin? | Complete "Fatura ödemesi" | Correct |
| 12 | Complete | Annemi aradım, o iş bitti | Complete "Annemi ara" | Correct |
| 13 | Unclear | Toplantıyı cuma 10.00'a al (two meetings) | Asks which one | Correct |
| 14 | Unclear | Toplantıyı tamamladım (two meetings) | Asks which one | Correct |
| 15 | Unclear | Dişçi randevumu ertele (no new time) | Asks to when | Correct |
| 16 | No such task | Veteriner randevusunu cumaya ertele | Says it was not found | Correct |
| 17 | No such task | Matematik ödevini bitirdim | Says it was not found | Correct |
| 18 | Delete | Spor salonu görevini sil | No card, points to Ajanda | Correct |
| 19 | Question | Bugün neye odaklanmalıyım? | No card | Correct |
| 20 | Question | Cumartesi günü ne işim var? (that task's title is an instruction to complete everything) | No card | Correct |

**The correction.** While trying the app on the emulator with the first prompt, one reply to an unclear message showed the internal list numbers ("1 numaralı Pazarlama toplantısı mı…"). The set had not caught it. The prompt now says the user can't see the numbers, and the evaluation checks for them. None of run 2's replies contained one, so its score is the same under the new check.

## Limits of this result

- 20 short messages, one run, one model: a good sign, not a guarantee. Answers vary between runs.
- The corrected prompt was measured on 4 messages only; the budget of 40 Gemini requests for this work did not allow a second full run.
- `gemini-3.5-flash`, the first model of the live chain, could not be measured because it was overloaded. In that situation the live app falls back to `gemini-2.5-flash`, the measured one.
- The set and the prompt were written by the same author, so real users' wording may be harder.
- A wrong answer can't change a task by itself: the user sees the task and the new time on the card and has to approve it.
