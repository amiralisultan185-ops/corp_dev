"use strict";

const canvas = document.querySelector("canvas");
const output = canvas.getContext("2d", { alpha: false });
const transition = document.createElement("canvas");
transition.width = canvas.width;
transition.height = canvas.height;
const backing = transition.getContext("2d", { alpha: false });
let ctx = output;
const W = 1600;
const H = 900;
const ice = "#8ee7ff";
const aqua = "#53d9fc";
const white = "#f5faff";
const soft = "#bfd9ea";
const gold = "#ffd298";
const photos = {};
const names = ["medicine", "body", "formulation", "food", "lab", "lumen", "villi", "blood", "research"];
const ready = Promise.all(names.map(async name => {
  const image = new Image();
  image.src = "assets/" + name + ".png";
  await image.decode();
  photos[name] = image;
}));
const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
const ease = x => { x = clamp(x); return x*x*(3-2*x); };
const mix = (a, b, x) => a + (b-a)*x;
const frac = x => x - Math.floor(x);
const seed = n => frac(Math.sin(n * 127.1 + 19.21) * 43758.5453);
const tau = 2 * Math.PI;

function polygon(points, fill) {
  ctx.beginPath();
  points.forEach(([x,y],i) => i ? ctx.lineTo(x,y) : ctx.moveTo(x,y));
  ctx.closePath();
  ctx.fillStyle = fill;
  ctx.fill();
}

function path(points, color, width = 2) {
  ctx.beginPath();
  points.forEach(([x,y],i) => i ? ctx.lineTo(x,y) : ctx.moveTo(x,y));
  ctx.strokeStyle = color;
  ctx.lineWidth = width;
  ctx.lineCap = "round";
  ctx.lineJoin = "round";
  ctx.stroke();
}

function ellipse(x, y, rx, ry, color, stroke = false) {
  ctx.beginPath();
  ctx.ellipse(x, y, rx, ry, 0, 0, tau);
  if (stroke) {
    ctx.strokeStyle = color;
    ctx.stroke();
  } else {
    ctx.fillStyle = color;
    ctx.fill();
  }
}

function box(x,y,w,h,r,fill,stroke) {
  ctx.beginPath();
  ctx.roundRect(x,y,w,h,r);
  ctx.fillStyle = fill;
  ctx.fill();
  if (stroke) {
    ctx.lineWidth = 1;
    ctx.strokeStyle = stroke;
    ctx.stroke();
  }
}

function label(value, x, y, size, weight = 400, color = white, align = "left") {
  ctx.font = weight + " " + size + "px Segoe UI, Arial, sans-serif";
  ctx.fillStyle = color;
  ctx.textBaseline = "alphabetic";
  ctx.textAlign = align;
  ctx.fillText(value, x, y);
}

function lines(values,x,y,size,lineHeight,weight,color) {
  values.forEach((value, i) => label(value,x,y+i*lineHeight,size,weight,color));
}

function shade(gradient, x1 = 0, y1 = 0, x2 = W, y2 = 0) {
  const wash = ctx.createLinearGradient(x1, y1, x2, y2);
  for (const [stop, color] of gradient) wash.addColorStop(stop, color);
  ctx.fillStyle = wash;
  ctx.fillRect(0,0,W,H);
}

function still(name, p, definition) {
  const [z1,z2,cx1,cx2,cy1,cy2,direction] = definition;
  const picture = photos[name];
  const z = mix(z1,z2,p);
  const height = H*z;
  const width = height * picture.width / picture.height;
  const x = (W-width)*mix(cx1,cx2,p);
  const y = (H-height)*mix(cy1,cy2,p);
  ctx.drawImage(picture,x,y,width,height);
  const deep = "rgba(4,16,34,.89)";
  const mid = "rgba(5,21,41,.65)";
  const clear = "rgba(5,21,41,0)";
  const stops = [[0,deep],[.18,mid],[.46,"rgba(5,21,41,.14)"],[.68,clear],[1,clear]];
  if (direction === "right") shade(stops, W, 0, 0, 0);
  else shade(stops);
  shade([[0,"#050e1f00"],[.70,"#050e1f00"],[.93,"#050e1fbc"],[1,"#050e1fe8"]],0,0,0,H);
  return (u,v) => [x+u*width,y+v*height];
}

function kicker(title, x, y) {
  path([[x,y-32],[x+39,y-32]], ice, 3);
  label(title,x,y,27,700,ice);
}

function caption(text) {
  ctx.font = "500 31px Segoe UI, Arial, sans-serif";
  const w = Math.ceil(ctx.measureText(text).width) + 64;
  box((W-w)/2,796,w,62,16,"rgba(5,17,33,.88)","rgba(160,216,251,.23)");
  label(text,W/2,837,31,500,white,"center");
}

function glow(x,y,r,alpha,color = "88,222,255") {
  const diffuse = ctx.createRadialGradient(x,y,0,x,y,r*4.8);
  diffuse.addColorStop(0,"rgba("+color+","+alpha*.9+")");
  diffuse.addColorStop(.24,"rgba("+color+","+alpha*.43+")");
  diffuse.addColorStop(1,"rgba("+color+",0)");
  ellipse(x,y,r*4.8,r*4.8,diffuse);
  ellipse(x,y,r,r,"rgba("+color+","+alpha+")");
  ellipse(x-r*.23,y-r*.21,r*.43,r*.43,"rgba(245,254,255,"+alpha*.91+")");
}

function tablet(x,y,scale,angle,alpha) {
  ctx.save();
  ctx.translate(x,y);
  ctx.rotate(angle);
  ctx.scale(scale,scale);
  ctx.globalAlpha *= alpha;
  const rim = ctx.createLinearGradient(0,-22,0,24);
  rim.addColorStop(0,"#d3eeff");
  rim.addColorStop(.65,"#93c9e8");
  rim.addColorStop(1,"#4d81a9");
  ellipse(0,8,44,19,rim);
  const top = ctx.createLinearGradient(-46,-28,40,23);
  top.addColorStop(0,"#e7f5ff");
  top.addColorStop(.5,"#f9fcff");
  top.addColorStop(1,"#b1d2e7");
  ellipse(0,0,44,19,top);
  for(let i=1;i<130;i++){
    const a=seed(i*14)*tau, r=Math.sqrt(seed(i*7));
    ellipse(43*r*Math.cos(a),18*r*Math.sin(a),.65,.49,"#507d9b25");
  }
  path([[-26,-12],[25,12]],"#7ba1bb70",2.25);
  path([[-27,-10],[24,14]],"#ffffff91",1);
  ctx.restore();
}

function factorList(items,x,y,dt) {
  items.forEach((text,i)=>{
    const a=ease((dt-.17-i*.33)/.59);
    ctx.save();
    ctx.globalAlpha*=a;
    const off=(1-a)*23;
    ellipse(x+off,y+i*61-11,3.4,3.4,ice);
    label(text,x+23+off,y+i*61,35,600);
    ctx.restore();
  });
}

function sceneTitle(t,p) {
  still("medicine",p,[1.011,1.092,.53,.75,.58,.51,"left"]);
  ctx.save();
  const a = ease((t+.05)/.77);
  ctx.globalAlpha *= a;
  ctx.translate(0,(1-a)*15);
  path([[105,266],[160,266]],ice,4);
  lines(["Дәрілік заттардың","биожетімділігі"],105,356,62,73,700,white);
  label("In vitro – in vivo корреляциясы",108,523,36,500,soft);
  ctx.restore();
}

function sceneBody(t,p) {
  const xy=still("body",p,[1.025,1.137,.65,.70,.24,.41,"left"]);
  kicker("БИОЖЕТІМДІЛІК",106,310);
  lines(["Дәрілік заттың жүйелік","қан айналымына жету","жылдамдығы мен үлесі"],106,389,44,57,650,white);
  const points=[[.656,.11],[.666,.21],[.697,.303],[.759,.355],[.75,.407],[.721,.472],[.681,.465],[.65,.555],[.717,.577],[.735,.61]];
  if(t>4.7){
    const position = clamp((t-4.7)/2.6)*(points.length-1);
    const i=Math.min(points.length-2,Math.floor(position));
    const a=position-i;
    const xy1=xy(mix(points[i][0],points[i+1][0],a),mix(points[i][1],points[i+1][1],a));
    glow(...xy1,4.8,.77,"255,203,130");
  }
  caption("Дәрілік заттың бір бөлігі жүйелік қан айналымына жетеді.");
}

function sceneFactors(t,p, food) {
  const phase=t-(food?16:10);
  const picture=food?"food":"formulation";
  still(picture,p,[1.022,1.091,.29,.15,.52,.58,"right"]);
  shade([[0,"#05112400"],[.46,"#05112400"],[.65,"#051124ad"],[1,"#051124f7"]]);
  kicker("БИОЖЕТІМДІЛІККЕ ӘСЕР ЕТЕТІН ФАКТОРЛАР",891,237);
  if(food){
    label("Ағза жағдайы",889,327,56,700);
    factorList(["Ішектегі орта (рН)","Асқазан-ішек моторикасы","Тағам"],901,420,phase);
    caption("Тағам мен асқазан-ішек жолының жағдайы сіңуге әсер етуі мүмкін.");
  }else{
    label("Дәрілік түр",889,327,56,700);
    factorList(["Бөлшек өлшемі","Ерігіштік","Қосымша заттар"],901,420,phase);
    caption("Құрам мен бөлшек өлшемі дәрілік заттың еруіне әсер етеді.");
  }
}

function sceneLab(t,p,close) {
  const xy=still("lab",p,close?[1.37,1.69,.83,.81,.67,.65,"left"]:[1.012,1.068,.59,.61,.46,.54,"left"]);
  shade([[0,"#051124fa"],[.25,"#051124d9"],[.45,"#05112435"],[.65,"#05112400"],[1,"#05112400"]]);
  kicker("IN VITRO",105,299);
  lines(close?["Еру профилін","өлшеу"]:["Еру сынағы"],103,382,61,68,700,white);
  if(!close) label("Қалақшалы аппарат",107,442,34,500,soft);
  const active=(t-22);
  if(close){
    const center=xy(.575,.645);
    for(let i=0;i<48;i++){
      const life=frac(active*(.17+seed(i+90)*.07)+seed(i+8));
      const angle=active*(1.8+seed(i*12))+seed(i+10)*tau;
      const r=life*(30+seed(i+121)*108);
      const [x,y]=center;
      const alpha=(1-life)*(.45+.34*seed(i+19))*ease((active-5.5)/1.4);
      glow(x+Math.cos(angle)*r,y-13-life*103+Math.sin(angle)*r*.26,1.6+seed(i+25)*1.7,alpha);
    }
  }else{
    [.367,.575,.793].forEach((x,i)=>{
      const [px,py]=xy(x,.601);
      for(let j=0;j<2;j++){
        const a=t*1.8+i+j*.36;
        const phase=frac(active*.64+j*.5);
        const ring=12+43*phase;
        ctx.lineWidth=1.45;
        ctx.beginPath();
        ctx.ellipse(px,py-11,ring,ring*.24,-.13,a,a+Math.PI*1.06);
        ctx.strokeStyle="rgba(150,231,255,"+Math.sin(phase*Math.PI)*.59+")";
        ctx.stroke();
      }
    });
  }
  caption(close?"Белгіленген уақытта еріген заттың үлесі өлшенеді.":"Қалақша еру ортасын белгіленген жылдамдықпен араластырады.");
}

function sceneLumen(t,p) {
  const xy=still("lumen",p,[1.028,1.125,.70,.68,.53,.54,"left"]);
  kicker("IN VIVO",105,296);
  lines(["Ішекте еру"],105,381,62,68,700,white);
  const [x,y]=xy(.69,.53);
  const progress=ease((t-35)/3.9);
  tablet(x,y+5*Math.sin(t*2),mix(1.06,.44,progress),-.27+(t-35)*.067,1-.88*progress);
  for(let i=0;i<57;i++){
    const q=clamp((t-35-.45-seed(i+47)*2.85)/1.16);
    const angle=t*.34+seed(i+17)*tau;
    const r=(9+seed(i+28)*178)*q;
    if(q>0) glow(x+r*Math.cos(angle),y+r*.61*Math.sin(angle)+q*38,
      (1.7+seed(i+24)*1.9)*(1-.28*q),Math.sin(q*Math.PI*.92)*.9);
  }
  caption("Дәрілік зат асқазан-ішек сұйықтығында ериді.");
}

function bezier(a,b,c,d,p) {
  const q=1-p;
  return q*q*q*a+3*q*q*p*b+3*q*p*p*c+p*p*p*d;
}

function sceneVilli(t,p) {
  const xy=still("villi",p,[1.016,1.119,.67,.7,.6,.52,"left"]);
  kicker("IN VIVO",105,276);
  lines(["Ішек қабырғасы","арқылы сіңу"],104,357,54,65,700,white);
  const local=t-39;
  for(let i=0;i<22;i++){
    const q=(local - i*.16 + .15)/2.33;
    if(q<0 || q>1) continue;
    const spread=(seed(i+15)-.5)*.125;
    const u=bezier(.475+spread,.57,.766+spread*.39,.642+spread*.4,q);
    const v=bezier(.377+spread,.455+spread,.477+spread*.47,.721+spread*.54,q);
    const pt=xy(u,v);
    const a=.87*ease(q/.14)*(1-ease((q-.89)/.12));
    glow(...pt,2.8+seed(i+2)*1.9,a,q>.63?"255,202,126":"88,222,255");
  }
  caption("Еріген молекулалар ішек эпителийінен өтіп, қылтамырларға түседі.");
}

function sceneBlood(t,p) {
  const xy=still("blood",p,[1.012,1.13,.72,.59,.50,.56,"left"]);
  kicker("IN VIVO",105,300);
  lines(["Қан айналымына","өту"],104,381,62,69,700,white);
  for(let i=0;i<24;i++){
    const q=frac((t-43)*(.26+seed(i+28)*.14)+seed(i+13));
    const x=bezier(.60,.62,.83,1.11,q)+.05*(seed(i+19)-.5)*(1+q);
    const y=bezier(.42,.44,.55,.69,q)+.17*(seed(i+40)-.5)*(1+q);
    glow(...xy(x,y),1.6+4.4*q,.83*ease(q/.2)*(1-ease((q-.78)/.22)),"255,210,147");
  }
  caption("Сіңген зат қылтамырлар арқылы қанға өтеді.");
}

function sceneGraph(t,p) {
  shade([[0,"#07172d"],[.58,"#123454"],[1,"#071b32"]],0,0,W,H);
  kicker("IN VITRO – IN VIVO",105,247);
  label("Корреляция",102,338,63,700);
  lines(["Еру мен сіңу үлестері","сәйкес уақыт нүктелерінде","салыстырылады."],107,434,34,45,500,soft);
  label("Шартты деректер",108,613,25,500,"#9ec0d6");
  box(662,95,838,681,31,"#081d35","#366281");
  const x=753, y=618, w=636, h=385;
  label("IN VIVO",x,155,28,700,gold);
  label("Сіңген үлес (%)",x,193,25,500,soft);
  for(let i=0;i<=5;i++){
    const xx=x+w*i/5, yy=y-h*i/5;
    path([[x,yy],[x+w,yy]],"#244664",1);
    path([[xx,y],[xx,y-h]],"#244664",1);
    label(String(i*20),x-15,yy+7,18,500,soft,"right");
    label(String(i*20),xx,y+35,18,500,soft,"center");
  }
  path([[x,y-h],[x,y],[x+w,y]],"#7199b6",2);
  const lineProgress=ease((t-47.59)/2.7);
  path([[x,y],[x+w*lineProgress,y-h*.923*lineProgress]],aqua,3);
  const observations=[[11,7],[24,24],[36,31],[48,45],[59,54],[72,69],[84,76],[95,90]];
  observations.forEach(([a,b], i)=>{
    const show=ease((t-47.82-i*.24)/.45);
    if(!show) return;
    const ux=x+w*a/100, uy=y-h*b/100;
    ctx.save();
    ctx.globalAlpha*=show;
    ellipse(ux,uy,6+2*show,6+2*show,gold);
    ctx.lineWidth=1;
    ellipse(ux,uy,11,11,"#ffe2b26b",true);
    ctx.restore();
  });
  label("IN VITRO",x+w,697,28,700,ice,"right");
  label("Еріген үлес (%)",x+w,736,25,500,soft,"right");
  caption("Корреляция зертханалық еру нәтижесін ағзадағы сіңумен байланыстырады.");
}

function sceneEnd(t,p) {
  still("research",p,[1.012,1.088,.73,.83,.51,.60,"left"]);
  kicker("ҚОРЫТЫНДЫ",105,208);
  lines(["Дәрілік препараттың","сапасы мен тиімділігі"],103,301,55,67,700,white);
  lines(["Еру сынағы сапаны бақылауға,","расталған корреляция дәрінің","сіңуін болжауға көмектеседі."],
    107,463,34,43,500,soft);
}

const timeline=[
  [0,sceneTitle],[4.45,sceneBody],
  [10,(t,p)=>sceneFactors(t,p,false)],[16,(t,p)=>sceneFactors(t,p,true)],
  [22,(t,p)=>sceneLab(t,p,false)],[28,(t,p)=>sceneLab(t,p,true)],
  [35,sceneLumen],[39,sceneVilli],[43,sceneBlood],
  [47,sceneGraph],[55,sceneEnd]
];

function draw(t) {
  ctx=output;
  ctx.setTransform(canvas.width/W,0,0,canvas.height/H,0,0);
  const index=timeline.findLastIndex(([start])=>t>=start);
  const [start,fn]=timeline[index];
  const next=timeline[index+1]?.[0] ?? 60;
  const duration=.48;
  const blend=index?ease((t-start)/duration):1;
  fn(t,clamp((t-start)/(next-start)));
  if(blend<1){
    ctx=backing;
    ctx.setTransform(canvas.width/W,0,0,canvas.height/H,0,0);
    const [lastStart,lastFn]=timeline[index-1];
    lastFn(start-.001,1);
    output.save();
    output.globalAlpha=1-blend;
    output.drawImage(transition,0,0,W,H);
    output.restore();
    ctx=output;
  }
}
