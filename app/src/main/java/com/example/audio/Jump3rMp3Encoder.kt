package com.example.audio

import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib

class Jump3rMp3Encoder(
  sampleRateHz: Int,
  bitrateKbps: Int,
) {
  private val lame: Lame
  private val flags: LameGlobalFlags

  init {
    val lameInstance = Lame()
    val ga = GainAnalysis()
    val bs = BitStream()
    val presets = Presets()
    val qupvt = QuantizePVT()
    val qu = Quantize()
    val vbr = VBRTag()
    val ver = Version()
    val id3 = ID3Tag()
    val rv = Reservoir()
    val tak = Takehiro()
    val mpg = MPGLib()
    val intf = Interface()
    val common = Common()

    lameInstance.setModules(ga, bs, presets, qupvt, qu, vbr, ver, id3, mpg)
    bs.setModules(ga, mpg, ver, vbr)
    id3.setModules(bs, ver)
    presets.setModules(lameInstance)
    qu.setModules(bs, rv, qupvt, tak)
    qupvt.setModules(tak, rv, lameInstance.enc.psy)
    rv.setModules(bs)
    tak.setModules(qupvt)
    vbr.setModules(lameInstance, bs, ver)
    mpg.setModules(intf, common)

    val gfp = lameInstance.lame_init()
    id3.id3tag_init(gfp)
    gfp.in_samplerate = sampleRateHz
    gfp.out_samplerate = sampleRateHz
    gfp.num_channels = 1
    gfp.brate = bitrateKbps
    gfp.quality = 2
    gfp.mode = MPEGMode.MONO
    gfp.VBR = VbrMode.vbr_off
    gfp.bWriteVbrTag = false
    gfp.write_id3tag_automatic = false
    lameInstance.lame_init_params(gfp)

    lame = lameInstance
    flags = gfp
  }

  fun encodeMonoPcm16(
    pcmShorts: ShortArray,
    sampleCount: Int,
    pcmIntsScratch: IntArray,
    mp3OutputBuffer: ByteArray,
  ): Int {
    for (i in 0 until sampleCount) {
      pcmIntsScratch[i] = pcmShorts[i].toInt() shl 16
    }
    return lame.lame_encode_buffer_int(
      flags,
      pcmIntsScratch,
      pcmIntsScratch,
      sampleCount,
      mp3OutputBuffer,
      0,
      mp3OutputBuffer.size,
    )
  }

  fun flush(mp3OutputBuffer: ByteArray): Int {
    return lame.lame_encode_flush(flags, mp3OutputBuffer, 0, mp3OutputBuffer.size)
  }

  fun close() {
    lame.lame_close(flags)
  }
}
