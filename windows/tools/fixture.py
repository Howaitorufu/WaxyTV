from pathlib import Path
import tempfile,subprocess, imageio_ffmpeg
root=Path(tempfile.gettempdir())/'WaxyTV-Test525'
root.mkdir(exist_ok=True)
subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(),'-loglevel','error','-y','-f','lavfi','-i','testsrc2=size=1280x720:rate=25','-f','lavfi','-i','sine=frequency=440:sample_rate=48000','-t','40','-c:v','libx264','-preset','ultrafast','-g','25','-c:a','aac','-movflags','+faststart',str(root/'fixture.mp4')],check=True)

subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(),'-loglevel','error','-y','-i',str(root/'fixture.mp4'),'-t','12','-c','copy','-f','mpegts',str(root/'demo.ts')],check=True)
(root/'demo.m3u8').write_text('#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:12\n#EXTINF:12,\ndemo.ts\n#EXT-X-ENDLIST\n',encoding='ascii')

subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(),'-loglevel','error','-y','-i',str(root/'fixture.mp4'),'-c','copy',str(root/'fixture.mkv')],check=True)
