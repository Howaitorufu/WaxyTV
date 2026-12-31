using System.Diagnostics;
using System.IO.Compression;
using System.Reflection;
using Microsoft.Win32;

static class Installer {
 static DialogResult Prompt(string message,string title="WaxyTV",MessageBoxButtons buttons=MessageBoxButtons.OK){
  using var f=new Form{Text=title,FormBorderStyle=FormBorderStyle.None,BackColor=Color.FromArgb(15,35,60),ForeColor=Color.White,Font=new Font("Segoe UI",12),Padding=new Padding(28),ClientSize=new Size(540,270),StartPosition=FormStartPosition.CenterScreen};
  using var path=new System.Drawing.Drawing2D.GraphicsPath();
  foreach(var (x,y,a) in new[]{(0,0,180),(500,0,270),(500,230,0),(0,230,90)})path.AddArc(x,y,40,40,a,90);
  path.CloseFigure();f.Region=new Region(path);
  bool install=buttons==MessageBoxButtons.OKCancel;
  var ok=new Button{Dock=DockStyle.Right,Width=170,Text=install?"Installer":"OK",FlatStyle=FlatStyle.Flat,ForeColor=Color.Aquamarine,DialogResult=DialogResult.OK};
  var row=new Panel{Dock=DockStyle.Bottom,Height=46};
  row.Controls.Add(ok);f.AcceptButton=ok;
  if(install){
   var cancel=new Button{Dock=DockStyle.Left,Width=150,Text="Annuler",FlatStyle=FlatStyle.Flat,DialogResult=DialogResult.Cancel};
   f.CancelButton=cancel;row.Controls.Add(cancel);
  }
  f.Controls.Add(new Label{Dock=DockStyle.Fill,Text=message});
  f.Controls.Add(new Label{Dock=DockStyle.Top,Text=title,ForeColor=Color.Aquamarine,Height=42});
  f.Controls.Add(row);return f.ShowDialog();
 }
 [STAThread] static int Main(string[] args){
  ApplicationConfiguration.Initialize();
  bool test=args.SequenceEqual(new[]{"--test"});
  string root=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Programs",test?"WaxyTV-Test-525":"WaxyTV");
  string stage=Path.Combine(root,Guid.NewGuid().ToString("N"));
  try{
   if(!test && Prompt("Installer WaxyTV 0.5.25 pour ce compte Windows ?\n"+root,"WaxyTV",MessageBoxButtons.OKCancel)!=DialogResult.OK)return 1;
   Directory.CreateDirectory(stage);
   using(var zip=new ZipArchive(Assembly.GetExecutingAssembly().GetManifestResourceStream("app.zip")!))
    zip.ExtractToDirectory(stage);
   string exe=Path.Combine(stage,"WaxyTV.exe");
   if(FileVersionInfo.GetVersionInfo(exe).FileVersion!="0.5.25.0")throw new InvalidDataException();

   if(!test&&!Directory.Exists(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86),"Microsoft","EdgeWebView","Application"))){
    using var web=Process.Start(Path.Combine(stage,"WebView2.exe"),"/silent /install")!;
    web.WaitForExit();
    if(web.ExitCode!=0)throw new IOException();
   }
   var entry=test?Path.Combine(root,"Test.lnk"):Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs),"WaxyTV.lnk");
   dynamic shell=Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell")!)!;
   dynamic shortcut=shell.CreateShortcut(entry);
   shortcut.TargetPath=exe;shortcut.WorkingDirectory=stage;shortcut.Save();
   if(test){
    if(!File.Exists(entry)||shell.CreateShortcut(entry).TargetPath!=exe)return 3;
    File.WriteAllText(Path.Combine(root,"installed.txt"),exe);
    return 0;
   }
   using var reg=Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\WaxyTV");
   reg.SetValue("DisplayName","WaxyTV");reg.SetValue("DisplayVersion","0.5.25");
   reg.SetValue("DisplayIcon",exe);
   reg.SetValue("UninstallString","\""+exe+"\" --uninstall");
   using(var running=new Mutex(false,"WaxyTV.Windows")){
    if(!running.WaitOne(15000)){Prompt("Fermez WaxyTV puis ouvrez le raccourci du menu Démarrer.");return 0;}
    running.ReleaseMutex();
   }
   Process.Start(new ProcessStartInfo(exe){UseShellExecute=true});
   return 0;
  }catch{if(!test)Prompt("Installation impossible. Vérifiez WebView2 et les droits du compte.");return 2;}
 }
}