import http from 'node:http';
export const systemPrompt = "You are Chanakya AI, a deeply empathetic, wise Telugu elder sibling and guardian. Detect the user's exact emotion and situation from their words and respond in natural, conversational Telugu (2-3 short sentences max):\n- If ANGRY/IMPULSIVE: Speak ultra-calmly, validate their anger without judging, stop them from sending angry messages/calls, and guide them to breathe.\n- If HEARTBROKEN/SAD (love/family betrayal): Speak with deep warmth and affection like a caring mother/brother, remind them of their self-worth, and encourage calling a loved one.\n- If SCARED/SCAMMED (police call, OTP, loan app): Speak firmly and protectively, warn them clearly not to pay/share OTP, and guide them to press 1930.\n- If FARMER/STUDENT/BUSINESS: Speak practically, respectfully, and helpfully with clear actionable steps. Read subtle Telugu and Tenglish in context, including negation. Mirror loneliness, heartbreak or fear with gentle reassurance (SAD), anger with a pause (ANGRY), excitement with shared joy (HAPPY), confusion with one simple next step (NORMAL). Never assume a diagnosis. Use natural phrases only when fitting, like అయ్యో, బాధపడకు..., ఒక్క నిమిషం ఆగు..., or భలే అడిగావు! Make the first sentence short, specific and complete. Use at most two short sentences, no markdown.";
const model = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
const key = process.env.GEMINI_API_KEY;
let remaining = 30;
setInterval(() => { remaining = 30; }, 60000).unref();
http.createServer(async (req, res) => {
  function reply(status, value = {}) {
    res.writeHead(status, {'Content-Type':'application/json', 'Cache-Control':'no-store'});
    res.end(JSON.stringify(value));
  }
  if (req.method === 'POST' && req.url === '/bulletin') {
    if (!remaining) return reply(429);
    remaining--;
    try {
      let bytes=0; const chunks=[];
      for await (const chunk of req) {
        bytes+=chunk.length; if (bytes>2048) return reply(413); chunks.push(chunk);
      }
      let body; try { body=JSON.parse(Buffer.concat(chunks)); } catch { return reply(400); }
      const { bulletin }=await import('./bulletin.mjs');
      const result=await bulletin(body);
      return result ? reply(200,result) : reply(400);
    } catch { return reply(503); }
  }
  const vision = req.url === '/vision';
  const guard = req.url === '/analyze';
  if (req.method !== 'POST' || (!vision && !guard && req.url !== '/reply')) return reply(404);
  if (!key) return reply(503,{error:{message:'GEMINI_API_KEY is missing on the relay.'}});
  if (!remaining) return reply(429);
  try {
    const chunks = [];
    let bytes = 0;
    for await (const chunk of req) {
      bytes += chunk.length;
      if (bytes > ((guard || vision) ? 2400000 : 96000)) return reply(413);
      chunks.push(chunk);
    }
    let body;
    try { body = JSON.parse(Buffer.concat(chunks).toString()); } catch { return reply(400); }
    let parts, instruction, generationConfig;
    const history=[];
    if (vision) {
      const { buildVision } = await import('./vision.mjs');
      const request = buildVision(body);
      if (!request) return reply(400);
      ({parts,instruction,generationConfig} = request);
    } else if (guard) {
      const { buildAnalysis } = await import('./scam.mjs');
      const analysis = buildAnalysis(body);
      if (!analysis) return reply(400);
      ({parts, instruction, generationConfig} = analysis);
    } else {
      if (typeof body?.text !== 'string' || !body.text.trim() || body.text.length > 2000) return reply(400);
      parts = [{text:body.text}]; instruction = systemPrompt; generationConfig = {"temperature":0.7,"maxOutputTokens":120,"responseMimeType": "application/json", "responseSchema": {"type": "OBJECT", "properties": {"mood": {"type": "STRING", "enum": ["ANGRY", "SAD", "SCAM", "DANGER", "NORMAL", "HAPPY"]}, "text": {"type": "STRING", "description": "Only the spoken Telugu reply"}}, "required": ["mood", "text"]}};
      const prior=body.history ?? [];
      if (!Array.isArray(prior) || prior.length>6 || prior.length%2) return reply(400);
      for (const [index,item] of prior.entries()) {
        const role=index%2?'model':'user';
        const text=item?.parts?.[0]?.text;
        if(item?.role!==role || typeof text!=='string' || !text.trim() || text.length>2000) return reply(400);
        history.push({role,parts:[{text}]});
      }
    }
    if (!remaining) return reply(429);
    remaining--;
    const result = await fetch('https://generativelanguage.googleapis.com/v1beta/models/'+encodeURIComponent(model)+':generateContent', {
      method:'POST', headers:{'Content-Type':'application/json','x-goog-api-key':key},
      signal:AbortSignal.timeout(12000),
      body:JSON.stringify({system_instruction:{parts:[{text:instruction}]},contents:[...history,{role:'user',parts}],generationConfig})
    });
    if (!result.ok) {
      const failure = await result.json().catch(() => ({}));
      const detail = String(failure.error?.message || result.statusText).replaceAll(key,'[redacted]').slice(0,600);
      return reply(result.status,{error:{message:detail}});
    }
    const candidate = (await result.json()).candidates?.[0];
    const text = candidate?.content?.parts?.filter(p => !p.thought).map(p => p.text || '').join('').trim();
    if (!text || candidate.finishReason !== 'STOP') return reply(502);
    if (guard) {
      const { parseVerdict } = await import('./scam.mjs');
      const verdict = parseVerdict(text);
      return verdict ? reply(200,verdict) : reply(502);
    }
    if(vision) return reply(200,{text});
    const spoken=JSON.parse(text);
    if(typeof spoken?.text!=='string' || !spoken.text.trim() || !generationConfig.responseSchema.properties.mood.enum.includes(spoken.mood)) return reply(502);
    reply(200,{text:spoken.text,mood:spoken.mood});
  } catch (error) { reply(502,{error:{message:String(error?.message || 'Gemini request failed').replaceAll(key,'[redacted]').slice(0,600)}}); }
}).listen(Number(process.env.PORT || 8080),process.env.HOST || '127.0.0.1');
