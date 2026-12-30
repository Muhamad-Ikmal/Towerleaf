// Run with node --test test.mjs. These tests use fixtures, not a live AI account.
import {test} from "node:test";
import assert from "node:assert/strict";
import worker from "./worker.mjs";
const plant={id:4321,scientific:"Example plant"};
const env={APP_TOKEN:"x".repeat(32),AI:{run:async()=>({response:{water:"Measure",food:"Read label",harvest:"Unknown"}})}};
const request=(token=env.APP_TOKEN,data=plant)=>new Request("https://example.org",{
  method:"POST",headers:{Authorization:"Bearer "+token},body:JSON.stringify(data)
});
const taxon={name:plant.scientific,id:plant.id,rank:"species",is_active:true,iconic_taxon_id:47126};
globalThis.fetch=async()=>Response.json({results:[taxon]});
test("gates access and plant identity", async()=>{
  assert.equal((await worker.fetch(request("wrong"),env)).status,401);
  assert.equal((await worker.fetch(request(env.APP_TOKEN,{...plant,scientific:"Fake name"}),env)).status,422);
  assert.equal((await worker.fetch(request(env.APP_TOKEN,{...plant,id:-1}),env)).status,400);
});
test("matches care response to a verified taxon",async()=>{
  const r=await worker.fetch(request(),env);
  assert.equal(r.status,200);
  assert.deepEqual(await r.json(),{...plant,water:"Measure",food:"Read label",harvest:"Unknown"});
});
test("refuses numeric dosing advice", async()=>{
  const ai={run:async()=>({response:{water:"Measure",food:"Use 20 mL",harvest:"Unknown"}})};
  assert.equal((await worker.fetch(request(),{...env,AI:ai})).status,502);
});
