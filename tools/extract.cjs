// Offline extraction of project-owned data from version 1.4.
const fs=require('node:fs'),path=require('node:path'),vm=require('node:vm');
const [base,dest]=process.argv.slice(2);
const write=(name,rows)=>fs.writeFileSync(path.join(dest,name+'.tsv'),rows.map(row=>row.map(x=>String(x??'').replace(/[\t\n\r]/g,' ')).join('\t')).join('\n')+'\n');
const ctx=vm.createContext({write});
for(const name of ['assets','world','expansion','atlas','combat','game','ninja','render'])
 vm.runInContext(fs.readFileSync(path.join(base,'src',name+'.js'),'utf8'),ctx);
vm.runInContext('('+function(){
write('assets',Object.entries(ASSET_URLS));
write('weapons',Object.entries(WEAPONS).map(([id,w])=>[id,w.name,w.icon,w.hand||w.icon,w.flag,w.damage,w.reach,w.arc,w.cd,w.time,w.hit,w.sound,w.shot,w.speed,w.life,w.hits,w.count,w.spread,w.trait,w.bomb?1:0,w.burn?1:0,w.chill?1:0,w.help,w.source,w.follow]));
write('heroes',Object.entries(HEROES).map(([id,h])=>[id,h.name,h.hp,h.speed,h.roll,h.cd,h.icon,h.flag,h.power,h.backstory,h.clan]));
write('enemies',Object.entries(ENEMIES).map(([id,e])=>[id,e.boss||e.name||CLASSIC_BESTIARY[id]||id,e.hp,e.r,e.aggro,e.boss?1:0,e.flag||({bamboo:'grove',frog:'tower',tengu:'peak'})[id],BESTIARY[id]?.[1]||({bat:'flank',reed:'pounce',lantern:'beam',mollusc:'tank',axolot:'beam',mole:'bounce',skull:'pollen',owl:'flank'})[id]||'pounce',AIR_FOES.has(id)?1:0,e.hint||BESTIARY[id]?.[4],NINJA_BOSS_LORE[id],ATLAS_DROPS[id]?.[1],ATLAS_DROPS[id]?.[2]]));
const clipRows=[];
const add=(id,clip,w,h,n,fps,sprite=id+clip,layout='strip')=>clipRows.push([id,clip,w,h,n,fps,sprite,layout]);
for(const id of Object.keys(ENEMIES)){
 if(id==='bamboo'){for(const [clip,n] of Object.entries({Idle:6,Walk:12,Charge:3,Attack:5,Hit:4}))add(id,clip,62,62,n,9);}
 else if(id==='frog'){add(id,'Idle',40,40,5,8,'frogIdle40x40');for(const [clip,n] of Object.entries({Charge:7,Attack:3,Jump:6,Hit:3}))add(id,clip,40,40,n,10);}
 else if(id==='dragonBoss')add(id,'Idle',44,44,1,1,'dragonBossHead');
 else if(EXTRA_BOSS_FRAMES[id]){for(const [clip,[w,h,n,sec]] of Object.entries(EXTRA_BOSS_FRAMES[id]))add(id,clip,w,h,n,1/sec);}
 else if(FIELD_BOSSES[id]){for(const [clip,[w,h,n]] of Object.entries(FIELD_BOSSES[id].clips))add(id,clip,w,h,n,9);}
 else add(id,'Idle',16,16,4,9,id,'directional');
}
write('clips',clipRows);
write('story',Object.entries(STORY).map(([id,s])=>[id,s.name,s.face,...s.lines]));
write('proofs',Object.entries(PROOFS).map(([id,p])=>[id,p.flag,p.name,...p.lines]));
write('endings',Object.entries(EPILOGUES).map(([id,p])=>[id,p.name,...p.lines]));
write('goals',Object.entries(GOALS).map(([id,p])=>[id,...p]));
write('clans',Object.values(CLANS).map(c=>Object.values(c)));
write('cache',Object.entries(FIELD_CACHES).map(([id,c])=>[id,...c]));
write('music',Object.entries(MUSIC_LIBRARY));
write('guides',Object.entries(FIELD_GUIDES).map(([id,g])=>[id,g.name,g.mark,g.before,g.after]));
write('shop',Object.entries({...SHOP_STOCK,...(typeof COMBAT_SHOP==="undefined"?{}:COMBAT_SHOP)}).map(([id,s])=>[id,s.name,s.icon,s.flag||WEAPONS[id]?.flag,s.cost]));
const maps=new Game().maps;
write('maps',Object.values(maps).map(m=>[m.id,m.area.name,m.area.music,m.w,m.h,...m.area.spawn,...(MAP_COLORS[m.id]||['#000000',0]),NINJA_AREAS[m.id]?.[2],UNLOCKS[m.id]]).concat([["training","Sân Tập Tam Tộc","archive",32,20,15,10,"#251f2a",0.13,"Đấu trường kiểm thử","dev"]]));
for(const m of Object.values(maps)){
 const rows=[];
 for(let y=0;y<m.h;y++)rows.push(['surface',...Array.from({length:m.w},(_,x)=>m.surface(x,y))]);
 for(const row of m.ground)rows.push(['tile',...row]);
 for(const o of m.scenery)rows.push(['scenery',o.art,o.sx,o.sy,o.w,o.h,o.x,o.y,o.sort]);
 for(const o of m.effects)rows.push(['effect',o.kind,o.x,o.y,o.offset,o.dir]);
 for(const o of m.blockers)rows.push(['block',o.x,o.y,o.w,o.h]);
 for(const o of m.npcs)rows.push(['npc',o.kind,o.x,o.y,o.creature?1:0]);
 for(const [id,x,y] of m.area.foes||[])rows.push(['foe',id,x*16+8,y*16+8]);
 for(const o of m.objects)rows.push(['object',o.id,o.label,o.kind,o.x,o.y,o.dest,o.entry?.[0],o.entry?.[1],o.gate,o.hiddenUntil,o.sprite?.[0],o.sprite?.[1],o.sprite?.[2],o.post,o.story,o.guide,o.clue]);
 write('map-'+m.id,rows);
}
}.toString()+')()',ctx);
