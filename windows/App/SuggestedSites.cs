partial class Sites {
 internal static bool AddSuggested(Profile target,Suggestion item){
  if(target.Sites.Any(x=>Valid(x.Url)&&new Uri(x.Url).AbsoluteUri==item.Url))return false;
  target.Sites.Add(new Site(item.Name,item.Url));
  return true;
 }

 void ShowSuggestions(){
  using var dialog=new Form{
   Text="WaxyStreamFree · Sites suggérés",StartPosition=FormStartPosition.CenterParent,
   BackColor=Look.Ink,ForeColor=Color.White,Font=new Font("Segoe UI",11),
   ClientSize=new Size(780,480),MinimumSize=new Size(620,420),ShowInTaskbar=false
  };
  var layout=new TableLayoutPanel{Dock=DockStyle.Fill,Padding=new Padding(16),ColumnCount=1,RowCount=4};
  layout.RowStyles.Add(new RowStyle(SizeType.Absolute,48));
  layout.RowStyles.Add(new RowStyle(SizeType.Percent,100));
  layout.RowStyles.Add(new RowStyle(SizeType.Absolute,112));
  layout.RowStyles.Add(new RowStyle(SizeType.Absolute,54));
  var status=new Label{Dock=DockStyle.Fill,TextAlign=ContentAlignment.MiddleLeft,UseMnemonic=false};
  var list=new ListView{Dock=DockStyle.Fill,View=View.Details,FullRowSelect=true,MultiSelect=false,
   HideSelection=false,BackColor=Look.Panel,ForeColor=Color.White,BorderStyle=BorderStyle.None};
  list.Columns.Add("Site",235);list.Columns.Add("Adresse",300);list.Columns.Add("Catégorie",170);
  var detail=new TextBox{ReadOnly=true,Multiline=true,ScrollBars=ScrollBars.Vertical,Dock=DockStyle.Fill,
   BackColor=Look.Ink,ForeColor=Color.White,BorderStyle=BorderStyle.None};
  var buttons=new FlowLayoutPanel{Dock=DockStyle.Fill,AutoScroll=true,WrapContents=false};
  Button Make(string text){
   var button=new Button{Text=text,AutoSize=true,Height=40,FlatStyle=FlatStyle.Flat,BackColor=Look.Panel,Padding=new Padding(6,3,6,3)};
   buttons.Controls.Add(button);return button;
  }
  var open=Make("Ouvrir");var add=Make("Ajouter à mes sites");var refresh=Make("Actualiser les suggestions");
  layout.Controls.Add(status);layout.Controls.Add(list);layout.Controls.Add(detail);layout.Controls.Add(buttons);
  dialog.Controls.Add(layout);
  Suggestion? Selected()=>list.SelectedItems.Count==1?list.SelectedItems[0].Tag as Suggestion:null;
  void UpdateChoice(){
   var item=Selected();
   open.Enabled=item!=null;
   add.Enabled=item!=null&&!profile.Sites.Any(x=>Valid(x.Url)&&new Uri(x.Url).AbsoluteUri==item.Url);
   add.Text=item!=null&&!add.Enabled?"Déjà dans Mes sites":"Ajouter à mes sites";
   detail.Text=item==null?"":item.Url+Environment.NewLine+item.Description;
  }
  FeedState? shown=null;
  void Render(){
   var state=Suggestions.Current;
   if(shown==state)return;
   var id=Selected()?.Id;
   shown=state;status.Text=state.Status;
   list.BeginUpdate();list.Items.Clear();
   foreach(var row in state.Sites){
    var entry=new ListViewItem(new[]{row.Name,new Uri(row.Url).Authority,row.Category}){Tag=row};
    list.Items.Add(entry);
    if(row.Id==id)entry.Selected=true;
   }
   list.EndUpdate();UpdateChoice();
  }
  list.SelectedIndexChanged+=(_,_)=>UpdateChoice();
  string? requested=null;
  open.Click+=(_,_)=>{if(Selected() is {} item){requested=item.Url;dialog.Close();}};
  add.Click+=(_,_)=>{
   if(Selected() is not {} item||!AddSuggested(profile,item))return;
   save();page=(profile.Sites.Count-1)/3;RefreshRows();UpdateChoice();
   status.Text="Site ajouté. Vous pouvez le choisir au démarrage dans Mes sites.";
  };
  refresh.Click+=async(_,_)=>{
   refresh.Enabled=false;status.Text="Actualisation…";
   await Task.Run(()=>Suggestions.Refresh(true));
   if(dialog.IsDisposed)return;
   refresh.Enabled=true;shown=null;Render();
  };
  using var timer=new System.Windows.Forms.Timer{Interval=500};
  timer.Tick+=(_,_)=>Render();timer.Start();Render();
  dialog.Shown+=(_,_)=>{shown=null;Render();};
  dialog.ShowDialog(this);
  if(requested!=null)use(requested);
 }
}
