"use strict";

async function makeMusic(){
  const sampleRate=48000;
  const total=60*sampleRate;
  const pulse=1.25;
  const chords=[
    [50,57,64,65,69],[46,53,60,62,65],[53,60,65,67,69],
    [48,55,62,64,67],[50,57,64,65,69],[46,53,60,62,65],
    [53,60,65,67,69],[48,55,62,64,67],[43,50,57,62,65],
    [46,53,60,62,65],[48,55,62,64,67],[50,57,64,65,69]
  ];
  const cn=new OfflineAudioContext(2,total,sampleRate);
  const mix=cn.createGain();
  const fade=cn.createGain();
  mix.connect(fade);
  fade.connect(cn.destination);
  fade.gain.setValueAtTime(0,0);
  fade.gain.linearRampToValueAtTime(.56,1.4);
  fade.gain.setValueAtTime(.56,57.2);
  fade.gain.linearRampToValueAtTime(0,60);

  function note(midi, when, duration, level, pad, position){
    if(when>=59.8) return;
    const f=440*2**((midi-69)/12);
    const env=cn.createGain();
    const pan=cn.createStereoPanner();
    pan.pan.value=position;
    env.connect(pan);
    pan.connect(mix);
    const attack=pad?.64:.028;
    env.gain.setValueAtTime(0,when);
    env.gain.linearRampToValueAtTime(level,when+attack);
    env.gain.exponentialRampToValueAtTime(level*(pad?.62:.12),when+duration*.67);
    env.gain.exponentialRampToValueAtTime(.000025,when+duration);
    env.gain.linearRampToValueAtTime(0,when+duration+.09);
    const harmonics=pad?[[1,.83],[2,.12],[3,.05]]:[[1,.85],[2,.24],[3,.075],[4.01,.022]];
    harmonics.forEach(([ratio,amp])=>{
      const osc=cn.createOscillator();
      const scale=cn.createGain();
      osc.frequency.value=f*ratio;
      if(pad && ratio===2) osc.detune.value=3;
      scale.gain.value=amp;
      osc.connect(scale);
      scale.connect(env);
      osc.start(when);
      osc.stop(when+duration+.09);
    });
  }

  chords.forEach((chord,i)=>{
    const when=5*i;
    chord.slice(0,4).forEach((m,j)=>note(m,when+j*.06,5.28,j===0?.038:.018,true,(j-1.5)*.18));
    const phrase=[[1,0],[2,1],[4,1.5],[3,2.5],[2,3.25]];
    (i===11?phrase.slice(0,3):phrase).forEach(([p,beat],j)=>{
      const m=chord[p]+(p===1?12:0);
      const time=when+.23+beat*pulse;
      const amp=j%2===0?.049:.032;
      const position=j%2===0?-.23:.18;
      note(m,time,2.12,amp,false,position);
      note(m,time+.34,2.15,amp*.21,false,-position);
      note(m,time+.67,1.7,amp*.095,false,position);
    });
  });

  const data=await cn.startRendering();
  const result={description:null,samples:[]};
  const b64=buffer=>btoa(String.fromCharCode(...new Uint8Array(buffer)));
  let failure;
  const encoder=new AudioEncoder({
    output(chunk,info){
      const arr=new Uint8Array(chunk.byteLength);
      chunk.copyTo(arr);
      if(info?.decoderConfig?.description) result.description=b64(info.decoderConfig.description);
      result.samples.push({data:b64(arr),timestamp:chunk.timestamp,key:true});
    },
    error(error){failure=error;}
  });
  encoder.configure({codec:"mp4a.40.2",sampleRate,numberOfChannels:2,bitrate:96000});
  const left=data.getChannelData(0), right=data.getChannelData(1);
  const frames=1024;
  for(let start=0;start<total+frames;start+=frames){
    if(failure) throw failure;
    const chunk=new Float32Array(frames*2);
    chunk.set(left.subarray(start,start+frames));
    chunk.set(right.subarray(start,start+frames),frames);
    const sample=new AudioData({data:chunk,format:"f32-planar",sampleRate,
      numberOfFrames:frames,numberOfChannels:2,timestamp:Math.round(start*1e6/sampleRate)});
    encoder.encode(sample);
    sample.close();
    if(encoder.encodeQueueSize>32) await new Promise(resolve=>encoder.addEventListener("dequeue",resolve,{once:true}));
  }
  await encoder.flush();
  encoder.close();
  return result;
}
