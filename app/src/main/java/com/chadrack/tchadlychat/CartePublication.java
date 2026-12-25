package com.chadrack.tchadlychat;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
public class CartePublication{
private final Activity a;
private final FirebaseFirestore db;
private final String moi;
private final Runnable apresChangement;
public CartePublication(Activity a,FirebaseFirestore db,String moi,Runnable apresChangement){
this.a=a;
this.db=db;
this.moi=moi;
this.apresChangement=apresChangement;
}
public View carte(DocumentSnapshot d){
final String id=d.getId();
final String auteur=d.getString("author");
final String texte=d.getString("text");
final String type=d.getString("mediaType");
final String url=d.getString("mediaUrl");
final Timestamp ts=d.getTimestamp("createdAt");
Boolean ed=d.getBoolean("edited");
final boolean modifie=ed!=null&&ed;
Long nc=d.getLong("commentCount");
final long nbCom=nc==null?0L:nc;
Object ro=d.get("reactions");
final Map<?,?> reacts=ro instanceof Map?(Map<?,?>)ro:new HashMap<String,Object>();
Object mo=reacts.get(moi);
final String mien=mo instanceof String?(String)mo:null;
final boolean estMoi=moi.equals(auteur);
final LinearLayout c=new LinearLayout(a);
c.setOrientation(LinearLayout.VERTICAL);
c.setPadding(dp(14),dp(12),dp(14),dp(10));
GradientDrawable f=new GradientDrawable();
f.setCornerRadius(dp(16));
f.setColor(Color.rgb(22,28,42));
f.setStroke(dp(2),Color.rgb(124,58,237));
c.setBackground(f);
c.setElevation(dp(6));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,0,0,dp(14));
c.setLayoutParams(lp);
if(auteur!=null&&!estMoi){
db.collection("blocks").document(moi+"_"+auteur).get().addOnSuccessListener(bd->{
if(bd.exists())c.setVisibility(View.GONE);
});
}
LinearLayout en=new LinearLayout(a);
en.setOrientation(LinearLayout.HORIZONTAL);
en.setGravity(Gravity.CENTER_VERTICAL);
final ImageView av=new ImageView(a);
av.setScaleType(ImageView.ScaleType.CENTER_CROP);
av.setBackgroundColor(Color.rgb(55,70,95));
av.setOutlineProvider(rondOutline());
av.setClipToOutline(true);
en.addView(av,new LinearLayout.LayoutParams(dp(46),dp(46)));
LinearLayout info=new LinearLayout(a);
info.setOrientation(LinearLayout.VERTICAL);
LinearLayout.LayoutParams pi=new LinearLayout.LayoutParams(0,-2,1f);
pi.setMargins(dp(10),0,dp(6),0);
en.addView(info,pi);
final TextView nom=new TextView(a);
nom.setText("…");
nom.setTextColor(Color.WHITE);
nom.setTextSize(16);
nom.setTypeface(null,Typeface.BOLD);
info.addView(nom);
TextView date=new TextView(a);
String dateTxt=ts==null?"":ilYA(ts.toDate().getTime());
date.setText(modifie?dateTxt+" · modifié":dateTxt);
date.setTextColor(Color.rgb(150,165,185));
date.setTextSize(12);
info.addView(date);
final TextView btnMenu=new TextView(a);
btnMenu.setText("⋮");
btnMenu.setTextColor(Color.WHITE);
btnMenu.setTextSize(22);
btnMenu.setGravity(Gravity.CENTER);
GradientDrawable rond=new GradientDrawable();
rond.setShape(GradientDrawable.OVAL);
rond.setColor(Color.rgb(55,70,95));
btnMenu.setBackground(rond);
en.addView(btnMenu,new LinearLayout.LayoutParams(dp(40),dp(40)));
btnMenu.setOnClickListener(x->menuPublication(btnMenu,id,auteur,texte,url,estMoi,mien));
c.addView(en);
if(auteur!=null){
db.collection("users").document(auteur).get().addOnSuccessListener(us->{
String p=us.getString("pseudo");
nom.setText(p==null?"Utilisateur":p);
Bitmap bm=decoder(us.getString("photoBase64"));
if(bm!=null)av.setImageBitmap(bm);
});
}
if(texte!=null&&!texte.isEmpty()){
TextView t=new TextView(a);
Liens.appliquer(a,t,texte);
t.setTextColor(Color.WHITE);
t.setTextSize(16);
t.setPadding(0,dp(10),0,dp(6));
c.addView(t);
}
if("image".equals(type)&&url!=null&&!url.isEmpty()){
ImageView im=new ImageView(a);
im.setScaleType(ImageView.ScaleType.CENTER_CROP);
im.setBackgroundColor(Color.rgb(20,28,40));
LinearLayout.LayoutParams pim=new LinearLayout.LayoutParams(-1,dp(260));
pim.setMargins(0,dp(8),0,0);
c.addView(im,pim);
chargerUrl(im,url);
im.setOnClickListener(x->ouvrirPhoto(url));
}
if("video".equals(type)&&url!=null&&!url.isEmpty()){
LinearLayout.LayoutParams pv=new LinearLayout.LayoutParams(-1,-2);
pv.setMargins(0,dp(8),0,0);
c.addView(VideoThumb.creer(a,url,40,x->{
Intent i=new Intent(a,VideoPlayerActivity.class);
i.putExtra("videoUrl",url);
a.startActivity(i);
}),pv);
}
int[] cnt=new int[3];
for(Object val:reacts.values()){
if("👍".equals(val))cnt[0]++;
else if("❤️".equals(val))cnt[1]++;
else if("😂".equals(val))cnt[2]++;
}
LinearLayout cntRow=new LinearLayout(a);
cntRow.setGravity(Gravity.CENTER_VERTICAL);
cntRow.setPadding(0,dp(10),0,dp(8));
TextView tReac=new TextView(a);
tReac.setText("👍 "+cnt[0]+"   ❤️ "+cnt[1]+"   😂 "+cnt[2]);
tReac.setTextColor(Color.rgb(200,210,225));
tReac.setTextSize(14);
cntRow.addView(tReac,new LinearLayout.LayoutParams(0,-2,1f));
TextView tCom=new TextView(a);
tCom.setText(nbCom+(nbCom>1?" commentaires":" commentaire"));
tCom.setTextColor(Color.rgb(150,165,185));
tCom.setTextSize(13);
cntRow.addView(tCom);
c.addView(cntRow);
View sep=new View(a);
sep.setBackgroundColor(Color.rgb(50,60,80));
c.addView(sep,new LinearLayout.LayoutParams(-1,dp(1)));
LinearLayout actions=new LinearLayout(a);
actions.setOrientation(LinearLayout.HORIZONTAL);
actions.setPadding(0,dp(10),0,0);
boolean aime="👍".equals(mien);
Button jaime=pill("👍 J'aime",aime?Color.rgb(37,99,235):Color.rgb(40,50,70));
jaime.setOnClickListener(x->reagir(id,"👍",aime));
jaime.setOnLongClickListener(x->{choisirReaction(id,mien);return true;});
LinearLayout.LayoutParams pa=new LinearLayout.LayoutParams(0,dp(44),1f);
pa.setMargins(0,0,dp(6),0);
actions.addView(jaime,pa);
Button comm=pill("💬 Commenter",Color.rgb(109,40,217));
comm.setOnClickListener(x->ouvrirCommentaires(id));
LinearLayout.LayoutParams pc=new LinearLayout.LayoutParams(0,dp(44),1f);
pc.setMargins(0,0,dp(6),0);
actions.addView(comm,pc);
Button part=pill("↗ Partager",Color.rgb(40,50,70));
part.setOnClickListener(x->SharePost.afficher(a,id,texte));
actions.addView(part,new LinearLayout.LayoutParams(0,dp(44),1f));
c.addView(actions);
c.addView(compteurVues(d));
return c;
}
private void menuPublication(View ancre,final String id,final String auteur,final String texte,final String url,final boolean estMoi,final String mien){
PopupMenu pm=new PopupMenu(a,ancre);
pm.getMenu().add(0,1,0,"👍 Interaction · J'aime / Réagir");
pm.getMenu().add(0,2,1,"💬 Commentaires · Voir / Ajouter");
if(estMoi){
if(texte!=null&&!texte.isEmpty())pm.getMenu().add(0,3,2,"✏ Modifier · Éditer ce post");
pm.getMenu().add(0,4,3,"🗑 Supprimer · Supprimer ce post");
}else{
pm.getMenu().add(0,6,3,"🚩 Signaler · Signaler ce post");
}
pm.getMenu().add(0,5,4,"↗ Partager · Envoyer ce post");
pm.getMenu().add(0,7,5,"📋 Copier · Copier le texte");
pm.getMenu().add(0,8,6,"🙈 Masquer · Ne plus voir ce post");
pm.setOnMenuItemClickListener(it->{
switch(it.getItemId()){
case 1:choisirReaction(id,mien);break;
case 2:ouvrirCommentaires(id);break;
case 3:modifier(id,texte);break;
case 4:supprimer(id);break;
case 5:SharePost.afficher(a,id,texte);break;
case 6:signaler(id,auteur);break;
case 7:copierTexte(texte);break;
case 8:masquer(id);break;
}
return true;
});
pm.show();
}
private void choisirReaction(final String id,final String mien){
final String[] em={"👍","❤️","😂","😮","😢"};
new android.app.AlertDialog.Builder(a)
.setTitle("Réagir")
.setItems(em,(x,w)->reagir(id,em[w],em[w].equals(mien)))
.show();
}
private void ouvrirCommentaires(String id){
marquerVue(id);
Intent i=new Intent(a,CommentairesActivity.class);
i.putExtra("postId",id);
a.startActivity(i);
}
private void supprimer(String id){
db.collection("posts").document(id).delete()
.addOnFailureListener(e->toast("Suppression impossible."));
}
private void signaler(final String id,final String auteur){
if(auteur==null)return;
final String[] motifs={"Spam","Harcèlement","Contenu inapproprié","Arnaque","Autre"};
new android.app.AlertDialog.Builder(a)
.setTitle("Signaler la publication")
.setItems(motifs,(x,w)->{
Map<String,Object> m=new HashMap<>();
m.put("reporter",moi);
m.put("reported",auteur);
m.put("postId",id);
m.put("type","post");
m.put("motif",motifs[w]);
m.put("createdAt",Timestamp.now());
db.collection("reports").add(m)
.addOnSuccessListener(r->toast("Signalement envoyé. Merci."))
.addOnFailureListener(e->toast("Signalement impossible."));
})
.setNegativeButton("Annuler",null)
.show();
}
private void modifier(final String id,String ancien){
final EditText et=new EditText(a);
et.setText(ancien);
et.setMinLines(3);
et.setGravity(Gravity.TOP);
new android.app.AlertDialog.Builder(a)
.setTitle("Modifier la publication")
.setView(et)
.setPositiveButton("Enregistrer",(x,w)->{
String t=et.getText().toString().trim();
if(t.isEmpty()||t.length()>1000){
toast("Texte vide ou trop long (max 1000 caractères).");
return;
}
db.collection("posts").document(id).update("text",t,"edited",true,"editedAt",Timestamp.now())
.addOnFailureListener(e->toast("Modification impossible."));
})
.setNegativeButton("Annuler",null)
.show();
}
private void reagir(String id,String e,boolean actif){
Object val=actif?FieldValue.delete():e;
db.collection("posts").document(id).update("reactions."+moi,val)
.addOnSuccessListener(x->{if(!actif)NotifPost.envoyer(id,"reaction");})
.addOnFailureListener(x->toast("Réaction impossible."));
}
private void copierTexte(String t){
if(t==null||t.trim().isEmpty()){toast("Rien à copier.");return;}
android.content.ClipboardManager cm=(android.content.ClipboardManager)a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
if(cm!=null){cm.setPrimaryClip(android.content.ClipData.newPlainText("publication",t));toast("Copié.");}
}
private Set<String> masqueesIds(){
return new HashSet<>(a.getSharedPreferences("tchadly_masquees",Activity.MODE_PRIVATE).getStringSet("ids",new HashSet<String>()));
}
private void masquer(String id){
Set<String> s=masqueesIds();
s.add(id);
a.getSharedPreferences("tchadly_masquees",Activity.MODE_PRIVATE).edit().putStringSet("ids",s).apply();
toast("Publication masquée.");
if(apresChangement!=null)apresChangement.run();
}
private void ouvrirPhoto(final String url){
new Thread(()->{
try{
HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
c.setConnectTimeout(15000);
c.setReadTimeout(30000);
ByteArrayOutputStream o=new ByteArrayOutputStream();
try(InputStream in=c.getInputStream()){
byte[] buf=new byte[65536];
int n;
while((n=in.read(buf))!=-1)o.write(buf,0,n);
}
final String b64=Base64.encodeToString(o.toByteArray(),Base64.NO_WRAP);
a.runOnUiThread(()->{
Intent i=new Intent(a,PhotoViewerActivity.class);
i.putExtra("imageBase64",b64);
a.startActivity(i);
});
}catch(Exception e){
toast("Photo indisponible.");
}
}).start();
}
private void chargerUrl(final ImageView im,final String url){
new Thread(()->{
try{
HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
c.setConnectTimeout(15000);
c.setReadTimeout(30000);
BitmapFactory.Options o=new BitmapFactory.Options();
o.inSampleSize=2;
try(InputStream in=c.getInputStream()){
final Bitmap bm=BitmapFactory.decodeStream(in,null,o);
if(bm!=null)a.runOnUiThread(()->im.setImageBitmap(bm));
}
}catch(Exception ignored){}
}).start();
}
private void marquerVue(String id){
if(db==null||moi==null||id==null)return;
db.collection("posts").document(id).update("vues",FieldValue.arrayUnion(moi));
}
private TextView compteurVues(DocumentSnapshot d){
Object v=d.get("vues");
int n=v instanceof List?((List<?>)v).size():0;
TextView t=new TextView(a);
t.setText("👁 "+n+" vue"+(n>1?"s":""));
t.setTextColor(Color.rgb(150,165,190));
t.setTextSize(12);
t.setPadding(dp(14),dp(2),0,0);
return t;
}
private String ilYA(long ms){
long s=(System.currentTimeMillis()-ms)/1000L;
if(s<60)return "maintenant";
long min=s/60L;
if(min<60)return min+"min";
long h=min/60L;
if(h<24)return h+"h";
long j=h/24L;
if(j<7)return j+"j";
if(j<364)return (j/7L)+"semaine";
return Math.max(1L,j/365L)+"an";
}
private void toast(final String s){
a.runOnUiThread(()->Toast.makeText(a,s,Toast.LENGTH_SHORT).show());
}
private Bitmap decoder(String photo){
if(photo==null||photo.isEmpty())return null;
try{
byte[] b=Base64.decode(photo,Base64.DEFAULT);
return BitmapFactory.decodeByteArray(b,0,b.length);
}catch(Exception e){
return null;
}
}
private Button pill(String texte,int couleur){
Button b=new Button(a);
b.setText(texte);
b.setAllCaps(false);
b.setTextColor(Color.WHITE);
b.setTextSize(13);
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(22));
g.setColor(couleur);
b.setBackground(g);
b.setMinHeight(0);
b.setMinimumHeight(0);
return b;
}
private ViewOutlineProvider rondOutline(){
return new ViewOutlineProvider(){
@Override public void getOutline(View v,Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}
};
}
private int dp(int v){
return(int)(v*a.getResources().getDisplayMetrics().density+0.5f);
}
}
