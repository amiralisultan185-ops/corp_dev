const B = Buffer;
const join = (...items) => B.concat(items.flat(Infinity));
const ascii = s => B.from(s,"ascii");
const zero = n => B.alloc(n);
const u8 = n => B.from([n]);
const u16 = n => { const b=B.alloc(2); b.writeUInt16BE(n); return b; };
const u32 = n => { const b=B.alloc(4); b.writeUInt32BE(n); return b; };
const fixed = n => u32(n*65536);
const box = (type,...parts) => {
  const payload=join(parts);
  return join(u32(payload.length+8),ascii(type),payload);
};
const full = (type, flags,...parts) => box(type,u32(flags),...parts);
const matrix=join(fixed(1),zero(12),fixed(1),zero(12),u32(0x40000000));
const movieClock=1000;
const length=60000;

function esds(audioSpecificConfig){
  const descriptor=(tag,...items)=>{
    const bytes=join(items);
    if(bytes.length>127) throw Error("ES descriptor exceeds one-byte size");
    return join(u8(tag),u8(bytes.length),bytes);
  };
  const dec=descriptor(0x04,u8(0x40),u8(0x15),zero(3),u32(128000),u32(96000),
    descriptor(0x05,audioSpecificConfig));
  return full("esds",0,descriptor(0x03,u16(2),u8(0),dec,descriptor(0x06,u8(2))));
}

function track({id,video,description,samples,offset,clock,step,skip}){
  const duration=samples.length*step;
  const handler=video?"vide":"soun";
  const visual=box("avc1",zero(6),u16(1),zero(16),u16(1920),u16(1080),fixed(72),fixed(72),
    zero(4),u16(1),zero(32),u16(24),u16(0xffff),box("avcC",description));
  const audio=box("mp4a",zero(6),u16(1),zero(8),u16(2),u16(16),zero(4),fixed(48000),esds(description));
  const lookup=[
    full("stsd",0,u32(1),video?visual:audio),
    full("stts",0,u32(1),u32(samples.length),u32(step)),
    full("stsc",0,u32(1),u32(1),u32(samples.length),u32(1)),
    full("stsz",0,u32(0),u32(samples.length),samples.map(sample=>u32(sample.data.length))),
    full("stco",0,u32(1),u32(offset))
  ];
  if(video) {
    const keys=samples.flatMap((sample,index)=>sample.key?[u32(index+1)]:[]);
    lookup.push(full("stss",0,u32(keys.length),keys));
  }
  const information=box("minf",video?full("vmhd",1,zero(8)):full("smhd",0,zero(4)),
    box("dinf",full("dref",0,u32(1),full("url ",1))),box("stbl",lookup));
  const media=box("mdia",full("mdhd",0,zero(8),u32(clock),u32(duration),u16(0x55c4),zero(2)),
    full("hdlr",0,zero(4),ascii(handler),zero(12),ascii(video?"Video":"Music"),zero(1)),information);
  const header=full("tkhd",7,zero(8),u32(id),zero(4),u32(length),zero(10),u16(0),
    u16(video?0:0x0100),zero(2),matrix,fixed(video?1920:0),fixed(video?1080:0));
  const edit=box("edts",full("elst",0,u32(1),u32(length),u32(skip),fixed(1)));
  return box("trak",header,edit,media);
}

function mux(video,audio){
  const ftyp=box("ftyp",ascii("isom"),u32(512),ascii("isomiso2avc1mp41"));
  const header=full("mvhd",0,zero(8),u32(movieClock),u32(length),fixed(1),u16(0x100),
    zero(10),matrix,zero(24),u32(3));
  const videoSize=video.samples.reduce((n,s)=>n+s.data.length,0);
  const skip=Math.max(0,Math.round(-audio.samples[0].timestamp*48000/1e6));
  if(audio.samples.length*1024-skip < 60*48000) throw Error("Audio encoder returned less than 60 seconds");
  const metadata=offset=>box("moov",header,
    track({...video,id:1,video:true,offset,clock:90000,step:3000,skip:0}),
    track({...audio,id:2,video:false,offset:offset+videoSize,clock:48000,step:1024,skip}));
  const moov=metadata(ftyp.length+metadata(0).length+8);
  const media=box("mdat",video.samples.map(s=>s.data),audio.samples.map(s=>s.data));
  return join(ftyp,moov,media);
}

module.exports={mux};
