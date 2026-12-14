const fs = require("node:fs/promises");
const path = require("node:path");
const { pathToFileURL } = require("node:url");
const { chromium } = require("playwright");
const { mux } = require("./mux.cjs");

const root = __dirname;
const target = path.resolve(root, "../../output/IVIVC_Kazakh_60s.mp4");
const entry = pathToFileURL(path.join(root, "studio.html")).href;
const mode = process.argv[2] ?? "render";

function readTrack(track) {
  return {
    description: Buffer.from(track.description, "base64"),
    samples: track.samples.map(({data,...rest})=>({...rest, data:Buffer.from(data,"base64")}))
  };
}

async function servePage(browser, url) {
  const page = await browser.newPage({ viewport:{width:1280,height:720} });
  page.on("pageerror", err => console.error("Page:",err.message));
  await page.goto(url);
  return page;
}

async function render(page) {
  await page.evaluate(async()=>{await ready; await document.fonts.ready;});
  if(mode==="stills") {
    for(const t of [2,7,13,19,25,32,37,41,45,52,57]) {
      await page.evaluate(t=>draw(t),t);
      await page.screenshot({path:path.join(root,"frame-"+t+".jpg"),type:"jpeg",quality:90});
    }
    return;
  }
  const [video,audio]=await Promise.all([
    page.evaluate(async()=>{
      const track={samples:[],description:null};
      const b64=buffer=>{
        const a=new Uint8Array(buffer);
        let string="";
        for(let i=0;i<a.length;i+=16384) string+=String.fromCharCode(...a.subarray(i,i+16384));
        return btoa(string);
      };
      let failure;
      const encoder=new VideoEncoder({
        output(chunk,info){
          const arr=new Uint8Array(chunk.byteLength);
          chunk.copyTo(arr);
          if (info?.decoderConfig?.description) track.description=b64(info.decoderConfig.description);
          track.samples.push({data:b64(arr),key:chunk.type==="key",timestamp:chunk.timestamp});
        },
        error(error){failure=error;}
      });
      encoder.configure({codec:"avc1.4d002a",width:1920,height:1080,bitrate:6200000,
        framerate:30,latencyMode:"realtime",hardwareAcceleration:"prefer-software",avc:{format:"avc"}});
      const cuts=[0,134,300,480,660,840,1050,1170,1290,1410,1650];
      for(let i=0;i<1800;i++){
        if(failure) throw failure;
        if(encoder.encodeQueueSize>=7) await encoder.flush();
        draw(i/30);
        const timestamp=Math.round(i*1e6/30);
        const frame=new VideoFrame(canvas,{timestamp,duration:Math.round((i+1)*1e6/30)-timestamp});
        encoder.encode(frame,{keyFrame:i%60===0 || cuts.includes(i)});
        frame.close();
        if(i%120===0) console.log("Encoded frame "+i);
      }
      await encoder.flush();
      encoder.close();
      if(track.samples.length!==1800) throw Error("Missing encoded frames "+track.samples.length);
      if(track.samples.some((x,i)=>x.timestamp!==Math.round(i*1e6/30))) throw Error("Unexpected AVC reordering");
      return track;
    }),
    (async()=>{
      const audioPage=await servePage(page.context().browser(),pathToFileURL(path.join(root,"music.html")).href);
      try{return await audioPage.evaluate(()=>makeMusic());}
      finally{await audioPage.close();}
    })()
  ]);
  await fs.writeFile(path.join(root,"tracks.json"),JSON.stringify({video,audio}));
  await finalize(video,audio);
}

async function finalize(video,audio) {
  const movie=mux(readTrack(video),readTrack(audio));
  await fs.writeFile(target,movie);
  console.log(JSON.stringify({file:target,bytes:movie.length,frames:video.samples.length,
    audioPackets:audio.samples.length,firstAudio:audio.samples[0].timestamp,lastAudio:audio.samples.at(-1).timestamp}));
}

async function verify(browser) {
  const uri=pathToFileURL(target).href;
  const page=await servePage(browser,entry);
  const metadata=await page.evaluate(async src=>{
    const video=document.createElement("video");
    video.muted=true;
    video.preload="auto";
    video.style.cssText="display:block;width:100vw;height:auto";
    document.body.replaceChildren(video);
    await new Promise((resolve,reject)=>{
      video.onloadedmetadata=resolve;
      video.onerror=()=>reject(new Error(video.error?.message));
      video.src=src;
    });
    window.reviewVideo=video;
    return {duration:video.duration,width:video.videoWidth,height:video.videoHeight,ready:video.readyState};
  },uri);
  if(metadata.duration!==60 || metadata.width!==1920 || metadata.height!==1080) {
    throw new Error("Incorrect playback metadata "+JSON.stringify(metadata));
  }
  const music=await page.evaluate(async src=>{
    const request=await fetch(src);
    const audioContext=new OfflineAudioContext(2,48000,48000);
    const audio=await audioContext.decodeAudioData(await request.arrayBuffer());
    let peak=0;
    let power=0;
    for(let channel=0;channel<audio.numberOfChannels;channel++){
      const samples=audio.getChannelData(channel);
      for(const value of samples){
        peak=Math.max(peak,Math.abs(value));
        power+=value*value;
      }
    }
    return {
      channels:audio.numberOfChannels,
      seconds:audio.duration,
      peakDbFS:20*Math.log10(peak),
      rmsDbFS:10*Math.log10(power/(audio.length*audio.numberOfChannels))
    };
  },uri);
  if(music.channels!==2 || Math.abs(music.seconds-60)>.05 || music.peakDbFS>-9 || music.rmsDbFS<-55) {
    throw new Error("Incorrect music track "+JSON.stringify(music));
  }
  const timestamps=[1,5,12,20,24,31,37,41,45,51,58,59.96];
  for(const t of timestamps){
    await page.evaluate(t=>new Promise((resolve,reject)=>{
      const video=window.reviewVideo;
      video.onseeked=resolve;
      video.onerror=()=>reject(new Error(video.error?.message));
      video.currentTime=t;
    }),t);
    await page.screenshot({path:path.join(root,"review-"+t+".jpg"),type:"jpeg",quality:88});
  }
  console.log(JSON.stringify({...metadata,music,decodedSampleTimes:timestamps}));
}

(async()=>{
  if(mode==="mux"){
    const {video,audio}=JSON.parse(await fs.readFile(path.join(root,"tracks.json"),"utf8"));
    await finalize(video,audio);
    return;
  }
  const browser=await chromium.launch({executablePath:"C:/Program Files/Google/Chrome/Application/chrome.exe",
    headless:true,args:["--disable-gpu","--no-sandbox","--allow-file-access-from-files"]});
  try{
    if(mode==="verify") await verify(browser);
    else {
      const page=await servePage(browser,entry);
      page.on("console",line=>console.log(line.text()));
      await render(page);
    }
  } finally { await browser.close(); }
})().catch(error=>{console.error(error);process.exitCode=1;});
