from pathlib import Path
import tempfile,subprocess, imageio_ffmpeg
root=Path(tempfile.gettempdir())/'WaxyTV-Test520'
root.mkdir(exist_ok=True)
subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(),'-loglevel','error','-y','-f','lavfi','-i','testsrc2=size=1280x720:rate=25','-f','lavfi','-i','sine=frequency=440:sample_rate=48000','-t','40','-c:v','libx264','-preset','ultrafast','-g','25','-c:a','aac','-movflags','+faststart',str(root/'fixture.mp4')],check=True)
