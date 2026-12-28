from pathlib import Path
import cv2,numpy as np,tempfile
root=Path(tempfile.gettempdir())/'WaxyTV-Test518'
root.mkdir(exist_ok=True)
writer=cv2.VideoWriter(str(root/'fixture.avi'),cv2.VideoWriter_fourcc(*'MJPG'),25,(640,480))
assert writer.isOpened()
for i in range(400):
 frame=np.zeros((480,640,3),np.uint8)
 frame[:]=(105,45,54)
 cv2.circle(frame,(75+i,240),58,(205,172,255),-1)
 cv2.putText(frame,'WaxyTV '+str(i),(24,75),cv2.FONT_HERSHEY_SIMPLEX,1,(255,255,255),2)
 writer.write(frame)
writer.release()
