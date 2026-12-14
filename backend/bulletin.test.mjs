import test from 'node:test';
import assert from 'node:assert/strict';
import {bulletin} from './bulletin.mjs';
test('local source dates survive a successful bulletin; partial outages never fabricate a price',async()=>{
 const previous=globalThis.fetch, key=process.env.DATA_GOV_IN_API_KEY;
 try {
  process.env.DATA_GOV_IN_API_KEY='fixture';
  globalThis.fetch=async url=>{
   const u=new URL(url);
   if(u.hostname==='geocoding-api.open-meteo.com') return Response.json({results:[{name:'Town',country_code:'IN',admin1:'Andhra Pradesh',latitude:17,longitude:82}]});
   if(u.hostname==='api.open-meteo.com') return Response.json({daily:{time:['2026-12-14'],temperature_2m_min:[20],temperature_2m_max:[30]}});
   if(u.searchParams.get('filters[district]')==='Unknown') throw Error();
   return Response.json({records:[{district:'Test',state:'Andhra Pradesh',arrival_date:'13/12/2026',market:'Local',commodity:'Paddy',modal_price:'2400'}]});
  };
  assert.equal(await bulletin({}),null);
  const full=await bulletin({place:'Town',district:'Test',state:'Andhra Pradesh'});
  assert.match(full.weather,/2026-12-14/); assert.match(full.market,/13\/12\/2026.*2400/);
  const partial=await bulletin({place:'Town',district:'Unknown',state:'Andhra Pradesh'});
  assert.match(partial.weather,/2026-12-14/); assert.doesNotMatch(partial.market,/2400/);
 } finally {globalThis.fetch=previous;if(key===undefined) delete process.env.DATA_GOV_IN_API_KEY;else process.env.DATA_GOV_IN_API_KEY=key;}
});
