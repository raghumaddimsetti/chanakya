// One row per source, with its own date. Market and weather failures are independent.
const cache=new Map();
async function json(url) {
  const r=await fetch(url,{signal:AbortSignal.timeout(4500)});
  if (!r.ok) throw Error('Source unavailable');
  return r.json();
}
async function weather(place,state) {
  const url=new URL('https://geocoding-api.open-meteo.com/v1/search');
  url.search=new URLSearchParams({name:place,count:'10',countryCode:'IN'});
  const {results}=await json(url);
  const site=results?.find(x=>x.country_code==='IN' && x.admin1?.toLowerCase()===state.toLowerCase());
  if(!site) throw Error();
  const api=new URL('https://api.open-meteo.com/v1/forecast');
  api.search=new URLSearchParams({latitude:site.latitude,longitude:site.longitude,timezone:'Asia/Kolkata',daily:'temperature_2m_min,temperature_2m_max',forecast_days:'1'});
  const {daily}=await json(api);
  const min=daily?.temperature_2m_min?.[0],max=daily?.temperature_2m_max?.[0];
  if(!Number.isFinite(min)||!Number.isFinite(max)) throw Error();
  return site.name+' వాతావరణం, '+daily.time[0]+'. కనిష్ఠం '+min+' డిగ్రీలు, గరిష్ఠం '+max+' డిగ్రీలు. మూలం Open-Meteo.';
}
async function mandi(district,state) {
  if(!process.env.DATA_GOV_IN_API_KEY) throw Error();
  const url=new URL('https://api.data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070');
  url.search=new URLSearchParams({'api-key':process.env.DATA_GOV_IN_API_KEY,format:'json',limit:'3','filters[district]':district,'filters[state]':state,'sort[arrival_date]':'desc'});
  const {records}=await json(url);
  const rows=(records??[]).filter(r=>r.district?.toLowerCase()===district.toLowerCase() && r.state?.toLowerCase()===state.toLowerCase() && r.arrival_date && Number(r.modal_price)>0);
  if(!rows.length) throw Error();
  return 'AGMARKNET మార్కెట్ నివేదిక. '+rows.map(r=>r.arrival_date+', '+r.market+', '+r.commodity+', క్వింటాలుకు '+r.modal_price+' రూపాయలు.').join(' ');
}
export async function bulletin(body) {
  const fields=['place','district','state'];
  if(!fields.every(k=>typeof body?.[k]==='string' && body[k].trim() && body[k].length<=80)) return null;
  const [place,district,state]=fields.map(k=>body[k].trim());
  const key=JSON.stringify([place,district,state]);
  const hit=cache.get(key); if(hit && hit.until>Date.now()) return hit.value;
  const [w,m]=await Promise.allSettled([weather(place,state),mandi(district,state)]);
  const value={weather:w.status==='fulfilled'?w.value:'స్థానిక వాతావరణ సమాచారం అందుబాటులో లేదు.',market:m.status==='fulfilled'?m.value:'స్థానిక మార్కెట్ ధరలు అందుబాటులో లేవు.'};
  if(cache.size>=200) cache.delete(cache.keys().next().value);
  cache.set(key,{value,until:Date.now()+300000});
  return value;
}
