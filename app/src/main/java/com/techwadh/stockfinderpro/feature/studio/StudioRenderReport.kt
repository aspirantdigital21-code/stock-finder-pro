package com.techwadh.stockfinderpro.feature.studio

/** Keep attribution and effective timing attached to the validated output, not UI layout. */
internal object StudioRenderReport {
    fun credits(project:StudioProject,settings:CreativeSettings,voice:NarrationAsset?,music:NarrationAsset?,
        stats:ExportStats?,rendered:List<RenderInputs.Segment>,renderedCueLengths:List<Long>):String{
        val ratio=settings.ratio;val edge=settings.edge;val exportProfile=settings.export
        val mute=settings.mute;val levels=settings.mix;val visual=settings.visual;val captions=settings.captions
        return buildString{
                        appendLine(StudioCodec.report(project))
                        voice?.let{appendLine("Narration: "+it.name+" · "+StudioTimeline.seconds(it.durationMs)+"s; starts at timeline zero, trimmed to video if longer. User-provided audio.")}
                        music?.let{appendLine("Music: "+it.name+" · "+StudioTimeline.seconds(it.durationMs)+"s; loop="+levels.loopMusic+"; user-provided audio.")}
                        appendLine("Audio mix: original "+(if(mute)0 else levels.source.percent)+"%, voice "+levels.voice.percent+"%, music "+levels.music.percent+"%; auto headroom; fades "+levels.source.fadeInMs+"/"+levels.source.fadeOutMs+", "+levels.voice.fadeInMs+"/"+levels.voice.fadeOutMs+", "+levels.music.fadeInMs+"/"+levels.music.fadeOutMs+" ms.")
                        appendLine("Visual effects: "+visual.transition.label+"; fade "+visual.fadeMs+" ms; intro="+visual.intro+"; outro="+visual.outro+"; motion="+visual.zoom.label+" "+visual.zoomPercent+"%; brightness="+visual.brightness+"; contrast="+visual.contrast+"; saturation="+visual.saturation)
                        appendLine("Burned captions: "+captions.enabled+"; font="+captions.style.font.label+"; color="+captions.style.color.label+"; position="+captions.style.position.label+"; size="+captions.style.sizePercent+"%; bold="+captions.style.bold+"; background="+captions.style.background)
                        if(captions.title.isNotBlank())appendLine("Opening title: "+captions.title+" · "+captions.titleSeconds+"s")
                        appendLine("Export profile: "+ratio+" · "+edge+"p · "+exportProfile.codec.label+" · FPS cap "+exportProfile.fps+" · target Mbps "+exportProfile.bitrateMbps+" (0=automatic/source)")
                        stats?.let{appendLine("Actual output: "+it.codec+" · "+(it.averageFps?.let{v->String.format(java.util.Locale.ROOT,"%.2f fps",v)}?:"FPS unknown")+" · bitrate "+(it.videoBitrate?.toString()?:"unknown")+" bps · encoder "+(it.encoder?:"unknown"))}
                        if(renderedCueLengths.isNotEmpty())appendLine("Effective scene timing (ms): "+renderedCueLengths.joinToString(", "))
                        appendLine("Rendered sources:")
                        rendered.forEachIndexed{i,s->
                            val still=s.still
                            if(still!=null){
                                appendLine("Scene "+(i+1)+": "+still.title+" · still image")
                                appendLine(still.provenance+" · "+still.rights)
                                appendLine("Vault SHA-256: "+still.sha256)
                                if(still.credit.isNotBlank())appendLine("Credit: "+still.credit)
                                still.origin?.let{appendLine(it.attribution())}
                                appendLine("Still duration: "+project.scenes[i].seconds+"s")
                            }else{
                                val record=checkNotNull(s.record)
                                appendLine("Scene "+(i+1)+": "+record.title)
                                appendLine("Source: "+record.source)
                                appendLine("Creator: "+record.creator)
                                appendLine("License: "+record.license+" "+record.licenseUrl)
                                appendLine("Credit: "+record.credit)
                                appendLine("Restrictions: "+record.restrictions)
                                appendLine("Source edit: "+StudioTimeline.seconds(project.scenes[i].sourceStartMs)+"–"+StudioTimeline.seconds(project.scenes[i].sourceStartMs+project.scenes[i].seconds*1000L)+"s")
                            }
                        }
                    }
    }
}
