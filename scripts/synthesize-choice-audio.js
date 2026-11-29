'use strict';

const fs = require('node:fs');
const path = require('node:path');

const rate = 8000;
const duration = 3;
const samples = rate * duration;
const output = path.join(__dirname, '../web-pwa/choice-audio');
const loopTone = (time, frequency) => Math.sin(2 * Math.PI * time * frequency);
const envelope = time => Math.sin(Math.PI * time / duration) ** 2;
const sound = {
  fire: [(t, n) => loopTone(t, 660) * (.5 + .5 * loopTone(t, 1)) * .12 + n * .03,
    (t, n) => loopTone(t, 90) * .04 + n * .12],
  earthquake: [(t, n) => loopTone(t, 49) * .12 + n * .08,
    (t, n) => loopTone(t, 33) * .07 + n * .06],
  flood: [(t, n) => n * (.13 + .05 * loopTone(t, 3)),
    (t, n) => n * .20 + loopTone(t, 56) * .04],
  metro: [(t, n) => loopTone(t, 55) * .09 + n * .05,
    (t, n) => loopTone(t, 75) * .06 + n * .07],
};

fs.mkdirSync(output, { recursive: true });
for (const [profile, tracks] of Object.entries(sound)) {
  tracks.forEach((sample, index) => {
    const bytes = Buffer.alloc(44 + samples * 2);
    bytes.write('RIFF', 0);
    bytes.writeUInt32LE(bytes.length - 8, 4);
    bytes.write('WAVEfmt ', 8);
    bytes.writeUInt32LE(16, 16);
    bytes.writeUInt16LE(1, 20);
    bytes.writeUInt16LE(1, 22);
    bytes.writeUInt32LE(rate, 24);
    bytes.writeUInt32LE(rate * 2, 28);
    bytes.writeUInt16LE(2, 32);
    bytes.writeUInt16LE(16, 34);
    bytes.write('data', 36);
    bytes.writeUInt32LE(samples * 2, 40);
    let seed = 0x706b62;
    let smooth = 0;
    for (let position = 0; position < samples; position++) {
      seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
      smooth = .73 * smooth + .27 * (seed / 0x80000000 - 1);
      const time = position / rate;
      const fade = Math.min(1, envelope(time) * 20);
      bytes.writeInt16LE(Math.round(sample(time, smooth) * fade * 32767), 44 + position * 2);
    }
    fs.writeFileSync(path.join(output, profile + '-' + (index + 1) + '.wav'), bytes);
  });
}
