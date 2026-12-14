import test from 'node:test';
import assert from 'node:assert/strict';
import {buildVision} from './vision.mjs';
test('all supported modes send the image and use mode-specific instructions',()=>{
 const modes=['SCENE','MEDICINE','CURRENCY','DOCUMENT','CROP'];
 const requests=modes.map(mode=>buildVision({mode,image:'/9j/AA=='}));
 assert.equal(new Set(requests.map(r=>r.instruction)).size,5);
 for(const r of requests) assert.equal(r.parts[0].inline_data.mime_type,'image/jpeg');
});
test('rejects arbitrary modes, URLs and oversized images',()=>{
 for(const body of [null,{mode:'constructor',image:'/9j/AA=='},{mode:'SCENE',image:'https://example.com'},{mode:'CROP',image:'/9j/'+'A'.repeat(2300000)}]) assert.equal(buildVision(body),null);
});
