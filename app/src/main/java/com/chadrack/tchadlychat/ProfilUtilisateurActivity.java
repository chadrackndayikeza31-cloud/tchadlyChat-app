package com.chadrack.tchadlychat;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
public class ProfilUtilisateurActivity extends Activity{
private static final String[] MOTIFS={"Spam","Harcèlement","Contenu inapproprié","Arnaque","Autre"};
private static final int VIOLET=Color.rgb(170,80,255);
private static final int GRIS=Color.rgb(150,165,190);
private String uid,moi,pseudoExtra;
private FirebaseFirestore db;
private DocumentSnapshot docUser,reqDoc;
private boolean bloque=false,ongletAmis=false;
private List<DocumentSnapshot> postsDocs=new ArrayList<>();
private List<DocumentSnapshot> listeA=new ArrayList<>(),listeB=new ArrayList<>();
private final Set<String> amisIds=new HashSet<>();
private ListenerRegistration regUser,regReq,regBloc,regA,regB,regPosts;
private ImageView ivPhoto;
private TextView tvNom,tvEmail,tvAmis,tvPubs,tvMembre,tabPubs,tabAmis,btnMenu;
private Button btnAction,btnAccepter,btnRefuser;
private LinearLayout rangeBoutons,tabPanel,pillEmail;
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
uid=getIntent().getStringExtra("uid");
pseudoExtra=getIntent().getStringExtra("pseudo");
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(uid==null||u==null){finish();return;}
moi=u.getUid();
db=FirebaseFirestore.getInstance();
Theme.appliquerFond(this);
construireUi();
}@Override
protected void onStart(){
super.onStart();
regUser=db.collection("users").document(uid).addSnapshotListener((d,e)->{
if(e!=null||d==null)return;
updateProfil(d);
});
regReq=db.collection("friend_requests").document(idPaire(moi,uid)).addSnapshotListener((d,e)->{
if(e!=null||d==null)return;
reqDoc=d.exists()?d:null;
updateBoutons();
});
regBloc=db.collection("blocks").document(moi+"_"+uid).addSnapshotListener((d,e)->{
if(e!=null||d==null)return;
bloque=d.exists();
});
regA=db.collection("friend_requests").whereEqualTo("from",uid).whereEqualTo("status","accepted").addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
listeA=s.getDocuments();
majAmis();
});
regB=db.collection("friend_requests").whereEqualTo("to",uid).whereEqualTo("status","accepted").addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
listeB=s.getDocuments();
majAmis();
});
regPosts=db.collection("posts").whereEqualTo("author",uid).addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
postsDocs=s.getDocuments();
if(tvPubs!=null)tvPubs.setText(String.valueOf(postsDocs.size()));
if(!ongletAmis)rafraichirOnglet();
});
}
@Override
protected void onStop(){
if(regUser!=null){regUser.remove();regUser=null;}
if(regReq!=null){regReq.remove();regReq=null;}
if(regBloc!=null){regBloc.remove();regBloc=null;}
if(regA!=null){regA.remove();regA=null;}
if(regB!=null){regB.remove();regB=null;}
if(regPosts!=null){regPosts.remove();regPosts=null;}
super.onStop();
}
private void updateProfil(DocumentSnapshot d){
docUser=d.exists()?d:null;
String nom=docUser==null?null:docUser.getString("pseudo");
if(nom==null||nom.trim().isEmpty())nom=pseudoExtra==null||pseudoExtra.trim().isEmpty()?"Utilisateur":pseudoExtra;
tvNom.setText(nom);
String email=docUser==null?null:docUser.getString("email");
if(email!=null&&!email.trim().isEmpty()){
tvEmail.setText("✉  "+email.trim());
pillEmail.setVisibility(View.VISIBLE);
}else{
pillEmail.setVisibility(View.GONE);
}
Timestamp creation=dateSure(docUser,"createdAt");
tvMembre.setText(creation==null?"—":new SimpleDateFormat("dd/MM/yyyy",Locale.FRANCE).format(creation.toDate()));
Bitmap bm=decoder(docUser==null?null:docUser.getString("photoBase64"));
ivPhoto.setImageBitmap(bm!=null?bm:AvatarUtil.creer(nom));
rafraichirOnglet();
}
private void majAmis(){
amisIds.clear();
for(DocumentSnapshot d:listeA){String t=d.getString("to");if(t!=null)amisIds.add(t);}
for(DocumentSnapshot d:listeB){String f=d.getString("from");if(f!=null)amisIds.add(f);}
tvAmis.setText(String.valueOf(amisIds.size()));
if(ongletAmis)rafraichirOnglet();
}
private void updateBoutons(){
rangeBoutons.setVisibility(View.GONE);
btnAction.setVisibility(View.VISIBLE);
if(uid.equals(moi)){
btnAction.setVisibility(View.GONE);
return;
}
String st=reqDoc==null?null:reqDoc.getString("status");
String from=reqDoc==null?null:reqDoc.getString("from");
if("accepted".equals(st)){
btnAction.setText("✓ Amis");
btnAction.setEnabled(false);
btnAction.setOnClickListener(null);
}else if("pending".equals(st)&&moi.equals(from)){
btnAction.setText("Annuler");
btnAction.setEnabled(true);
btnAction.setOnClickListener(v->annulerDemande());
}else if("pending".equals(st)){
btnAction.setVisibility(View.GONE);
rangeBoutons.setVisibility(View.VISIBLE);
}else{
btnAction.setText("Ajouter");
btnAction.setEnabled(true);
btnAction.setOnClickListener(v->envoyerDemande());
}
}
private void envoyerDemande(){
Map<String,Object> m=new HashMap<>();
m.put("from",moi);
m.put("to",uid);
m.put("status","pending");
m.put("createdAt",Timestamp.now());
db.collection("friend_requests").document(idPaire(moi,uid)).set(m)
.addOnSuccessListener(v->{toast("Demande envoyée.");NotifAmi.envoyer(uid);})
.addOnFailureListener(e->toast("Demande impossible."));
}
private void annulerDemande(){
db.collection("friend_requests").document(idPaire(moi,uid)).delete()
.addOnSuccessListener(v->toast("Demande annulée."))
.addOnFailureListener(e->toast("Annulation impossible."));
}
private void accepter(){
db.collection("friend_requests").document(idPaire(moi,uid)).update("status","accepted")
.addOnSuccessListener(v->{creerConversationAmi();toast("Ami ajouté.");})
.addOnFailureListener(e->toast("Action impossible."));
}
private void refuser(){
db.collection("friend_requests").document(idPaire(moi,uid)).delete()
.addOnSuccessListener(v->toast("Demande refusée."))
.addOnFailureListener(e->toast("Action impossible."));
}
private void creerConversationAmi(){
Map<String,Object> m=new HashMap<>();
m.put("sender",moi);
m.put("receiver",uid);
m.put("type","system");
m.put("text","Vous pouvez commencer à discuter");
m.put("timestamp",Timestamp.now());
m.put("delivered",false);
m.put("seen",false);
m.put("deleted",false);
m.put("cache",false);
db.collection("private_messages").document("sys_"+idPaire(moi,uid)).set(m);
}private void construireUi(){
ScrollView sv=new ScrollView(this);
sv.setBackgroundColor(Color.rgb(10,14,28));
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setGravity(Gravity.CENTER_HORIZONTAL);
root.setPadding(0,0,0,dp(24));
LinearLayout entete=new LinearLayout(this);
entete.setOrientation(LinearLayout.HORIZONTAL);
entete.setGravity(Gravity.CENTER_VERTICAL);
entete.setPadding(dp(8),dp(12),dp(8),dp(12));
entete.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{Color.rgb(90,0,230),Color.rgb(130,20,245)}));
TextView retour=new TextView(this);
retour.setText("⬅️");
retour.setTextSize(24);
retour.setTextColor(Color.WHITE);
retour.setPadding(dp(10),0,dp(14),0);
retour.setOnClickListener(v->finish());
entete.addView(retour);
TextView marque=new TextView(this);
marque.setText("");
marque.setTextSize(20);
marque.setTextColor(Color.WHITE);
marque.setTypeface(null,Typeface.BOLD);
entete.addView(marque,new LinearLayout.LayoutParams(0,-2,1f));
btnMenu=new TextView(this);
btnMenu.setText("⋮");
btnMenu.setTextSize(24);
btnMenu.setTextColor(Color.WHITE);
btnMenu.setPadding(dp(12),0,dp(12),0);
btnMenu.setOnClickListener(v->ouvrirMenu());
entete.addView(btnMenu);
if(uid.equals(moi))btnMenu.setVisibility(View.GONE);
root.addView(entete,new LinearLayout.LayoutParams(-1,-2));
FrameLayout cadre=new FrameLayout(this);
GradientDrawable anneau=new GradientDrawable();
anneau.setShape(GradientDrawable.OVAL);
anneau.setColor(Color.TRANSPARENT);
anneau.setStroke(dp(3),VIOLET);
cadre.setBackground(anneau);
ivPhoto=new ImageView(this);
ivPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
ivPhoto.setBackgroundColor(Color.rgb(55,70,95));
ivPhoto.setOutlineProvider(rondOutline());
ivPhoto.setClipToOutline(true);
ivPhoto.setOnClickListener(v->cliquerPhoto());
cadre.addView(ivPhoto,new FrameLayout.LayoutParams(dp(160),dp(160),Gravity.CENTER));
TextView camera=new TextView(this);
camera.setText("📷");
camera.setTextSize(18);
camera.setGravity(Gravity.CENTER);
GradientDrawable rond=new GradientDrawable();
rond.setShape(GradientDrawable.OVAL);
rond.setColor(VIOLET);
camera.setBackground(rond);
camera.setOnClickListener(v->startActivity(new Intent(this,ModifierProfilActivity.class)));
cadre.addView(camera,new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.BOTTOM|Gravity.END));
if(!uid.equals(moi))camera.setVisibility(View.GONE);
LinearLayout.LayoutParams lpCadre=new LinearLayout.LayoutParams(dp(170),dp(170));
lpCadre.setMargins(0,dp(18),0,0);
root.addView(cadre,lpCadre);
tvNom=texte("",22,true,Color.WHITE);
tvNom.setGravity(Gravity.CENTER);
tvNom.setPadding(0,dp(12),0,0);
root.addView(tvNom,new LinearLayout.LayoutParams(-1,-2));
pillEmail=new LinearLayout(this);
pillEmail.setGravity(Gravity.CENTER);
pillEmail.setPadding(dp(16),dp(8),dp(16),dp(8));
pillEmail.setBackground(fondArrondi(Color.rgb(30,36,60),22));
tvEmail=texte("",14,false,Color.rgb(220,225,240));
pillEmail.addView(tvEmail);
LinearLayout.LayoutParams lpPill=new LinearLayout.LayoutParams(-2,-2);
lpPill.setMargins(0,dp(10),0,0);
root.addView(pillEmail,lpPill);
pillEmail.setVisibility(View.GONE);
LinearLayout stats=new LinearLayout(this);
stats.setOrientation(LinearLayout.HORIZONTAL);
stats.setGravity(Gravity.CENTER);
stats.setPadding(dp(8),dp(14),dp(8),dp(14));
stats.setBackground(fondArrondi(Color.rgb(20,26,44),18));
tvAmis=texte("0",18,true,Color.WHITE);
tvPubs=texte("0",18,true,Color.WHITE);
tvMembre=texte("—",14,true,Color.WHITE);
stats.addView(colonne("Amis",tvAmis),new LinearLayout.LayoutParams(0,-2,1f));
stats.addView(colonne("Publications",tvPubs),new LinearLayout.LayoutParams(0,-2,1f));
stats.addView(colonne("Membre depuis",tvMembre),new LinearLayout.LayoutParams(0,-2,1f));
LinearLayout.LayoutParams lpStats=new LinearLayout.LayoutParams(-1,-2);
lpStats.setMargins(dp(16),dp(18),dp(16),0);
root.addView(stats,lpStats);
btnAction=bouton("Ajouter",Color.rgb(0,122,255));
btnAction.setOnClickListener(v->envoyerDemande());
LinearLayout.LayoutParams lpAct=new LinearLayout.LayoutParams(-1,dp(52));
lpAct.setMargins(dp(16),dp(18),dp(16),0);
root.addView(btnAction,lpAct);
rangeBoutons=new LinearLayout(this);
rangeBoutons.setOrientation(LinearLayout.HORIZONTAL);
rangeBoutons.setVisibility(View.GONE);
btnAccepter=bouton("✔ Accepter",Color.rgb(46,180,95));
btnAccepter.setOnClickListener(v->accepter());
rangeBoutons.addView(btnAccepter,new LinearLayout.LayoutParams(0,dp(52),1f));
btnRefuser=bouton("✖ Refuser",Color.rgb(190,45,55));
btnRefuser.setOnClickListener(v->refuser());
LinearLayout.LayoutParams lpRef=new LinearLayout.LayoutParams(0,dp(52),1f);
lpRef.setMargins(dp(8),0,0,0);
rangeBoutons.addView(btnRefuser,lpRef);
LinearLayout.LayoutParams lpRange=new LinearLayout.LayoutParams(-1,-2);
lpRange.setMargins(dp(16),dp(18),dp(16),0);
root.addView(rangeBoutons,lpRange);
LinearLayout onglets=new LinearLayout(this);
onglets.setOrientation(LinearLayout.HORIZONTAL);
tabPubs=texte("🖼 Publications",15,true,VIOLET);
tabPubs.setGravity(Gravity.CENTER);
tabPubs.setPadding(0,dp(14),0,dp(10));
tabPubs.setOnClickListener(v->{ongletAmis=false;rafraichirOnglet();});
onglets.addView(tabPubs,new LinearLayout.LayoutParams(0,-2,1f));
tabAmis=texte("👥 Amis",15,true,GRIS);
tabAmis.setGravity(Gravity.CENTER);
tabAmis.setPadding(0,dp(14),0,dp(10));
tabAmis.setOnClickListener(v->{ongletAmis=true;rafraichirOnglet();});
onglets.addView(tabAmis,new LinearLayout.LayoutParams(0,-2,1f));
LinearLayout.LayoutParams lpOng=new LinearLayout.LayoutParams(-1,-2);
lpOng.setMargins(0,dp(22),0,0);
root.addView(onglets,lpOng);
tabPanel=new LinearLayout(this);
tabPanel.setOrientation(LinearLayout.VERTICAL);
tabPanel.setPadding(dp(14),dp(10),dp(14),0);
root.addView(tabPanel,new LinearLayout.LayoutParams(-1,-2));
sv.addView(root);
setContentView(sv);
rafraichirOnglet();
}
private void cliquerPhoto(){
String photo=docUser==null?null:docUser.getString("photoBase64");
if(photo==null||photo.isEmpty()){
try{
Bitmap bm=AvatarUtil.creer(nomAuteur());
java.io.ByteArrayOutputStream bos=new java.io.ByteArrayOutputStream();
bm.compress(Bitmap.CompressFormat.PNG,100,bos);
photo=Base64.encodeToString(bos.toByteArray(),Base64.DEFAULT);
}catch(Exception e){
toast("Impossible d'afficher la photo.");
return;
}
}
Intent i=new Intent(this,PhotoViewerActivity.class);
i.putExtra("imageBase64",photo);
startActivity(i);
}
private void ouvrirMenu(){
PopupMenu pm=new PopupMenu(this,btnMenu);
pm.getMenu().add(0,1,0,bloque?"✅ Débloquer":"🚫 Bloquer");
pm.getMenu().add(0,2,1,"🚩 Signaler");
pm.setOnMenuItemClickListener(it->{
if(it.getItemId()==1)basculerBlocage();
else choisirMotif();
return true;
});
pm.show();
}
private void basculerBlocage(){
String id=moi+"_"+uid;
if(bloque){
db.collection("blocks").document(id).delete()
.addOnSuccessListener(v->toast("Utilisateur débloqué."))
.addOnFailureListener(e->toast("Action impossible."));
}else{
Map<String,Object> m=new HashMap<>();
m.put("blocker",moi);
m.put("blocked",uid);
m.put("createdAt",Timestamp.now());
db.collection("blocks").document(id).set(m)
.addOnSuccessListener(v->toast("Utilisateur bloqué."))
.addOnFailureListener(e->toast("Action impossible."));
}
}
private void choisirMotif(){
new AlertDialog.Builder(this)
.setTitle("Signaler cet utilisateur")
.setItems(MOTIFS,(d,w)->signaler(MOTIFS[w]))
.setNegativeButton("Annuler",null)
.show();
}
private void signaler(String motif){
Map<String,Object> m=new HashMap<>();
m.put("reporter",moi);
m.put("reported",uid);
m.put("motif",motif);
m.put("createdAt",Timestamp.now());
db.collection("reports").add(m)
.addOnSuccessListener(r->toast("Signalement envoyé."))
.addOnFailureListener(e->toast("Signalement impossible."));
}
private void rafraichirOnglet(){
if(tabPubs==null||tabPanel==null)return;
tabPubs.setTextColor(ongletAmis?GRIS:VIOLET);
tabAmis.setTextColor(ongletAmis?VIOLET:GRIS);
tabPanel.removeAllViews();
if(!ongletAmis){
if(postsDocs.isEmpty()){
tabPanel.addView(texte("Aucune publication pour le moment.",14,false,GRIS));
return;
}
List<DocumentSnapshot> tri=new ArrayList<>(postsDocs);
Collections.sort(tri,(x,y)->Long.compare(msPost(y),msPost(x)));
CartePublication cartes=new CartePublication(this,db,moi,()->rafraichirOnglet());
for(DocumentSnapshot p:tri)tabPanel.addView(cartes.carte(p));
}else{
if(amisIds.isEmpty()){
tabPanel.addView(texte("Aucun ami pour le moment.",14,false,GRIS));
return;
}
int n=0;
for(String id:amisIds){
if(n++>=60)break;
tabPanel.addView(ligneAmi(id));
}
}
}
private Button boutonVoirPubs(){
Button b=bouton("📰 Voir les publications ("+postsDocs.size()+")",Color.rgb(90,0,230));
b.setOnClickListener(v->{
Intent i=new Intent(this,PostsActivity.class);
i.putExtra("auteur",uid);
startActivity(i);
});
b.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(50)));
return b;
}
private LinearLayout cartePost(DocumentSnapshot p){
LinearLayout c=new LinearLayout(this);
c.setOrientation(LinearLayout.VERTICAL);
c.setPadding(dp(14),dp(12),dp(14),dp(12));
c.setBackground(fondArrondi(Color.rgb(20,26,44),18));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,0,0,dp(12));
c.setLayoutParams(lp);
String nom=nomAuteur();
LinearLayout haut=new LinearLayout(this);
haut.setOrientation(LinearLayout.HORIZONTAL);
haut.setGravity(Gravity.CENTER_VERTICAL);
ImageView av=new ImageView(this);
av.setScaleType(ImageView.ScaleType.CENTER_CROP);
Bitmap bm=decoder(docUser==null?null:docUser.getString("photoBase64"));
av.setImageBitmap(bm!=null?bm:AvatarUtil.creer(nom));
av.setOutlineProvider(rondOutline());
av.setClipToOutline(true);
haut.addView(av,new LinearLayout.LayoutParams(dp(40),dp(40)));
LinearLayout infos=new LinearLayout(this);
infos.setOrientation(LinearLayout.VERTICAL);
infos.setPadding(dp(10),0,0,0);
infos.addView(texte(nom,15,true,Color.WHITE));
infos.addView(texte(ilYA(p.getTimestamp("createdAt")),12,false,GRIS));
haut.addView(infos,new LinearLayout.LayoutParams(0,-2,1f));
c.addView(haut);
String txt=p.getString("text");
if(txt!=null&&!txt.trim().isEmpty()){
TextView t=texte(txt,15,false,Color.rgb(225,230,240));
t.setPadding(0,dp(10),0,dp(6));
c.addView(t);
}
String media=p.getString("mediaUrl");
String b64=p.getString("imageBase64");
String type=p.getString("type");
if(media!=null&&!media.trim().isEmpty()&&!"video".equals(type)){
ImageView img=new ImageView(this);
img.setScaleType(ImageView.ScaleType.CENTER_CROP);
img.setBackgroundColor(Color.rgb(55,70,95));
LinearLayout.LayoutParams li=new LinearLayout.LayoutParams(-1,dp(220));
li.setMargins(0,dp(8),0,0);
c.addView(img,li);
new Thread(()->{
try{
java.net.HttpURLConnection hc=(java.net.HttpURLConnection)new java.net.URL(media).openConnection();
hc.setConnectTimeout(10000);
hc.setReadTimeout(10000);
android.graphics.Bitmap bmi=BitmapFactory.decodeStream(hc.getInputStream());
hc.disconnect();
if(bmi!=null)runOnUiThread(()->img.setImageBitmap(bmi));
}catch(Exception ignored){}
}).start();
img.setOnClickListener(v->{
Intent i=new Intent(this,PhotoViewerActivity.class);
i.putExtra("imageBase64",b64==null?"":b64);
startActivity(i);
});
}else if(media!=null&&!media.trim().isEmpty()&&"video".equals(type)){
TextView vid=texte("🎥 Vidéo",14,true,VIOLET);
vid.setPadding(0,dp(8),0,0);
c.addView(vid);
}
Object ro=p.get("reactions");
int nbR=ro instanceof Map?((Map<?,?>)ro).size():0;
Object co=p.get("commentCount");
long nbC=co instanceof Number?((Number)co).longValue():0L;
LinearLayout pied=new LinearLayout(this);
pied.setOrientation(LinearLayout.HORIZONTAL);
pied.setPadding(0,dp(6),0,0);
pied.addView(texte("👍 "+nbR,13,false,GRIS),new LinearLayout.LayoutParams(0,-2,1f));
pied.addView(texte("💬 "+nbC,13,false,GRIS));
c.addView(pied);
return c;
}
private String nomAuteur(){
String p=docUser==null?null:docUser.getString("pseudo");
if(p!=null&&!p.trim().isEmpty())return p;
return pseudoExtra==null||pseudoExtra.trim().isEmpty()?"Utilisateur":pseudoExtra;
}private LinearLayout ligneAmi(final String id){
LinearLayout row=new LinearLayout(this);
row.setOrientation(LinearLayout.HORIZONTAL);
row.setGravity(Gravity.CENTER_VERTICAL);
row.setPadding(dp(12),dp(10),dp(12),dp(10));
row.setBackground(fondArrondi(Color.rgb(20,26,44),16));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,0,0,dp(8));
row.setLayoutParams(lp);
final ImageView av=new ImageView(this);
av.setScaleType(ImageView.ScaleType.CENTER_CROP);
av.setBackgroundColor(Color.rgb(55,70,95));
av.setOutlineProvider(rondOutline());
av.setClipToOutline(true);
row.addView(av,new LinearLayout.LayoutParams(dp(44),dp(44)));
final TextView nom=texte("…",15,true,Color.WHITE);
nom.setPadding(dp(12),0,0,0);
row.addView(nom,new LinearLayout.LayoutParams(0,-2,1f));
db.collection("users").document(id).get().addOnSuccessListener(us->{
String p=us.getString("pseudo");
String v=p==null||p.trim().isEmpty()?"Utilisateur":p;
nom.setText(v);
Bitmap bm=decoder(us.getString("photoBase64"));
av.setImageBitmap(bm!=null?bm:AvatarUtil.creer(v));
});
row.setOnClickListener(v->{
Intent i=new Intent(this,ProfilUtilisateurActivity.class);
i.putExtra("uid",id);
startActivity(i);
});
return row;
}
private String ilYA(Timestamp ts){
if(ts==null)return "";
long s=(System.currentTimeMillis()-ts.toDate().getTime())/1000L;
if(s<60)return "maintenant";
long min=s/60L;
if(min<60)return min+"min";
long h=min/60L;
if(h<24)return h+"h";
long j=h/24L;
if(j<7)return j+"j";
return new SimpleDateFormat("dd/MM/yyyy",Locale.FRANCE).format(ts.toDate());
}
private long msPost(DocumentSnapshot p){
Timestamp t=dateSure(p,"createdAt");
return t==null?0L:t.toDate().getTime();
}
private ViewOutlineProvider rondOutline(){
return new ViewOutlineProvider(){
@Override public void getOutline(View v,Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}
};
}
private LinearLayout colonne(String libelle,TextView num){
LinearLayout c=new LinearLayout(this);
c.setOrientation(LinearLayout.VERTICAL);
c.setGravity(Gravity.CENTER);
num.setGravity(Gravity.CENTER);
c.addView(num);
TextView lab=texte(libelle,12,false,GRIS);
lab.setGravity(Gravity.CENTER);
c.addView(lab);
return c;
}private TextView texte(String t,int size,boolean gras,int couleur){
TextView v=new TextView(this);
v.setText(t);
v.setTextSize(size);
v.setTextColor(couleur);
if(gras)v.setTypeface(null,Typeface.BOLD);
return v;
}
private Button bouton(String t,int couleur){
Button b=new Button(this);
b.setText(t);
b.setAllCaps(false);
b.setTextColor(Color.WHITE);
b.setTextSize(15);
b.setTypeface(null,Typeface.BOLD);
b.setBackground(fondArrondi(couleur,14));
return b;
}
private GradientDrawable fondArrondi(int c,int rayon){
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(rayon));
g.setColor(c);
return g;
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
private Timestamp dateSure(DocumentSnapshot d,String champ){
if(d==null)return null;
try{
Object o=d.get(champ);
if(o instanceof Timestamp)return (Timestamp)o;
if(o instanceof Number)return new Timestamp(new java.util.Date(((Number)o).longValue()));
if(o instanceof String){
try{return new Timestamp(new java.util.Date(Long.parseLong((String)o)));}catch(Exception e){}
try{return new Timestamp(new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).parse(((String)o).substring(0,10)));}catch(Exception e){}
}
}catch(Exception ignored){}
return null;
}
private void toast(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
private String idPaire(String a,String b){return a.compareTo(b)<0?a+"_"+b:b+"_"+a;}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
