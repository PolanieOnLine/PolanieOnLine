/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU Affero General Public License as        *
 *   published by the Free Software Foundation; either version 3 of the    *
 *   License, or (at your option) any later version.                       *
 *                                                                         *
 ***************************************************************************/

"use strict";
const assert=require("node:assert/strict"),{test}=require("node:test"),{readFileSync}=require("node:fs"),vm=require("node:vm"),ts=require("typescript"),{deflateRawSync}=require("node:zlib");
function harness(){
 const frames=[],actions=[];
 class Element{constructor(tag){this.tagName=tag;this.children=[];this.value="";this.textContent="";this.classList={add(){},remove(){},toggle(){}};}append(...children){children.forEach(child=>this.appendChild(child));}appendChild(child){this.children.push(child);return child;}replaceChildren(...children){this.children=[];this.append(...children);}setAttribute(key,value){this[key]=value;}addEventListener(key,value){this["on"+key]=value;}querySelectorAll(){return [];}}
 class DialogContentComponent{constructor(){this.componentElement=new Element("div");this.buttons=[];}setFrame(frame){this.frame=frame;}addButton(text,onclick){const button=new Element("button");button.textContent=text;button.onclick=onclick;this.buttons.push(button);return button;}}
 class FloatingWindow{constructor(title,content){this.content=content;frames.push(this);}setId(){}setTitle(title){this.title=title;}close(){this.content.onParentClose();}}
 const exports={};vm.runInNewContext(ts.transpileModule(readFileSync(__dirname+"/AdminInspectDialog.ts","utf8"),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText,{exports,atob,TextDecoder,Uint8Array,window:{Zlib:require("marauroa/inflate").Zlib},document:{createElement:tag=>new Element(tag),createTextNode:text=>Object.assign(new Element("text"),{textContent:text})},navigator:{clipboard:{writeText(){}}},require:name=>({"marauroa":{marauroa:{clientFramework:{sendAction:action=>actions.push(action)}}},"../toolkit/DialogContentComponent":{DialogContentComponent},"../toolkit/FloatingWindow":{FloatingWindow}})[name]});
 return {Dialog:exports.AdminInspectDialog,frames,actions};
}
function event(overrides={}){return {phase:"open",window_id:"admin-window",request:JSON.stringify({type:"inspect",target:"Zed",visual:"1"}),payload:JSON.stringify({title:"Zed",sections:[{id:"quests",title:"Zadania",columns:["Klucz","Stan"],rows:[["susi","2026"],["plink_toy","done;<html><img src=x>"],["campfire","done;1;5"]],details:[]}]}),...overrides};}
test("quest keys are searchable and server markup is rendered literally",()=>{const h=harness();h.Dialog.show(event());const d=h.frames[0].content;d.search.value="plink";d.search.oninput();assert.equal(d.count.textContent,"1 / 3");const body=d.table.children[1];assert.equal(body.children.length,1);assert.equal(body.children[0].children[1].textContent,"done;<html><img src=x>");body.children[0].onclick();assert.ok(d.details.value.includes("Klucz: plink_toy"));assert.equal(d.details.readOnly,true);});
test("refresh retains the target and closed windows reject delayed snapshots",()=>{const h=harness();h.Dialog.show(event());const d=h.frames[0].content;d.buttons[1].onclick();assert.equal(h.actions[0].target,"Zed");assert.equal(h.actions[0].inspection_window,"admin-window");h.frames[0].close();h.Dialog.show(event({phase:"refresh"}));assert.equal(h.frames.length,1);h.Dialog.show(event({window_id:"next"}));h.Dialog.show(event({phase:"refresh",payload:event().payload.replace("Zed","Wrong target")}));assert.equal(h.frames[1].title,"Inspect · Zed");});
test("logout closes the administrator snapshot",()=>{const h=harness();h.Dialog.show(event());h.Dialog.closeOnLogout();h.Dialog.show(event({phase:"refresh"}));assert.equal(h.frames.length,1);});

test("contained item refresh uses Marauroa's encoded path instead of an array",()=>{const h=harness();h.Dialog.show(event({request:JSON.stringify({type:"inspect",visual:"1",target:"#21",target_path:[7,"bag",21],inspection_zone:"zone-a"})}));h.frames[0].content.buttons[1].onclick();assert.equal(h.actions[0].target_path,"[7\tbag\t21]");assert.equal(h.actions[0].inspection_zone,"zone-a");});

test("large compressed snapshots preserve full Unicode quest states in the window",()=>{
 const h=harness(),data=event(),state="żółć😀".repeat(40000);
 const snapshot=JSON.parse(data.payload);snapshot.sections[0].rows=[["large-quest",state]];
 const payload=JSON.stringify(snapshot);assert.ok(Buffer.byteLength(payload)>256*1024);
 h.Dialog.show({...data,payload:JSON.stringify({title:"Aktualizacja klienta",sections:[]}),payload_compressed:deflateRawSync(Buffer.from(payload)).toString("base64")});
 const dialog=h.frames[0].content;assert.equal(dialog.table.children[1].children[0].children[1].textContent,state);
});

test("invalid compressed snapshots do not replace the current window",()=>{
 const h=harness();h.Dialog.show(event());
 h.Dialog.show(event({window_id:"broken",payload_compressed:"not a valid compressed snapshot"}));
 assert.equal(h.frames[0].title,"Inspect · Zed");assert.equal(h.frames[0].content.windowId,"admin-window");
});
