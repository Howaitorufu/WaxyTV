partial class Home {
 bool fullscreen=true;
 public void ToggleScreen(){
  var screen=Screen.FromControl(this);
  fullscreen=!fullscreen;
  var area=screen.WorkingArea;
  Bounds=fullscreen?screen.Bounds:Rectangle.Inflate(area,-area.Width/12,-area.Height/12);
 }
 internal void TestF11(){var msg=new Message();ProcessCmdKey(ref msg,Keys.F11);}
 protected override bool ProcessCmdKey(ref Message msg,Keys key){
  if(key==Keys.F11){ToggleScreen();return true;}
  return base.ProcessCmdKey(ref msg,key);
 }
 void Manage(){
  if(!Unlock())return;
  Clear();body.Padding=Padding.Empty;
  body.Controls.Add(new Sites(P,store.Save,url=>_=Browser(true),Start));
 }

}
