package com.chadrack.tchadlychat;import android.app.Activity;import android.content.Intent;import android.graphics.Bitmap;import android.graphics.BitmapFactory;import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
public class DiscussionsActivity extends Activity{
private static final int SEUIL_BADGE=1;
private static class Conv{String partner;long time;long tTexte;String texte;int nonLus;}
private String moi;
private String filtre="";
private final java.util.Set<String> epingles=new java.util.HashSet<>();
private boolean modeTransfert=false;
private boolean modePartage=false;
private String texteLien;
private String transfertMsgId;
private FirebaseFirestore db;
private LinearLayout liste;
private ListenerRegistration regEnvoyes,regRecus;
private List<DocumentSnapshot> envoyes=new ArrayList<>();
private List<DocumentSnapshot> recus=new ArrayList<>();
private final Map<String,Conv> conv=new HashMap<>();
private final Map<String,String> pseudos=new HashMap<>();
private static final java.util.Map<String,Bitmap> PHOTOS=new java.util.HashMap<>();
private final java.util.Set<String> amisAcceptes=new java.util.HashSet<>();
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
Theme.appliquerFond(this);
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null){finish();return;}
moi=u.getUid();
epingles.addAll(getSharedPreferences("tchadly_epingles",MODE_PRIVATE).getStringSet("uids",new java.util.HashSet<String>()));
modeTransfert="transfert".equals(getIntent().getStringExtra("mode"));
transfertMsgId=getIntent().getStringExtra("messageId");
modePartage="partage".equals(getIntent().getStringExtra("mode"));
texteLien=getIntent().getStringExtra("texte");
modeTransfert="transfert".equals(getIntent().getStringExtra("mode"));
transfertMsgId=getIntent().getStringExtra("messageId");
modePartage="partage".equals(getIntent().getStringExtra("mode"));
texteLien=getIntent().getStringExtra("texte");
db=FirebaseFirestore.getInstance();
FrameLayout root=new FrameLayout(this);
if(!Theme.fondPersonnalise(this))if(!Theme.fondPersonnalise(this))root.setBackgroundColor(Color.rgb(12,16,26));
ScrollView sv=new ScrollView(this);
liste=new LinearLayout(this);
liste.setOrientation(LinearLayout.VERTICAL);
liste.setPadding(dp(12),dp(4),dp(12),dp(70));sv.addView(liste);
FrameLayout.LayoutParams lpSv=new FrameLayout.LayoutParams(-1,-1);
lpSv.topMargin=dp(108);
root.addView(sv,lpSv);
LinearLayout haut=new LinearLayout(this);
haut.setOrientation(LinearLayout.HORIZONTAL);
haut.setGravity(Gravity.CENTER_VERTICAL);
haut.setBackgroundColor(Color.rgb(20,28,40));
haut.setPadding(dp(16),0,dp(16),0);
TextView titre=new TextView(this);
titre.setText(modeTransfert?"Transférer à…":(modePartage?"Partager à…":"Discussion"));
titre.setTextColor(Color.WHITE);
titre.setTextSize(20);
titre.setTypeface(null,Typeface.BOLD);
haut.addView(titre,new LinearLayout.LayoutParams(-1,-2));
FrameLayout.LayoutParams lpHaut=new FrameLayout.LayoutParams(-1,dp(56));
lpHaut.gravity=Gravity.TOP;
root.addView(haut,lpHaut);
EditText recherche=new EditText(this);
recherche.setHint("🔍 Rechercher une personne…");
recherche.setHintTextColor(Color.rgb(120,135,160));
recherche.setTextColor(Color.WHITE);
recherche.setSingleLine(true);
GradientDrawable fond=new GradientDrawable();
fond.setCornerRadius(dp(12));
fond.setColor(Color.rgb(30,40,58));
recherche.setBackground(fond);
recherche.setPadding(dp(14),0,dp(14),0);
recherche.addTextChangedListener(new TextWatcher(){
@Override
public void beforeTextChanged(CharSequence s,int st,int c,int a){}
@Override
public void onTextChanged(CharSequence s,int st,int bf,int c){
filtre=s.toString().trim().toLowerCase(Locale.ROOT);
afficher();
}
@Override
public void afterTextChanged(Editable s){}
});
FrameLayout.LayoutParams lpRech=new FrameLayout.LayoutParams(-1,dp(44));
lpRech.gravity=Gravity.TOP;
lpRech.setMargins(dp(12),dp(62),dp(12),0);
root.addView(recherche,lpRech);
setContentView(root);
Theme.appliquerFond(this);
BarreNav.ajouter(this,BarreNav.DISCUSSION);
}
@Override
protected void onStart(){
super.onStart();
regEnvoyes=db.collection("private_messages").whereEqualTo("sender",moi).addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
envoyes=s.getDocuments();
reconstruire();
});
regRecus=db.collection("private_messages").whereEqualTo("receiver",moi).addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
recus=s.getDocuments();
reconstruire();
});
}
@Override
protected void onStop(){
if(regEnvoyes!=null){regEnvoyes.remove();regEnvoyes=null;}
if(regRecus!=null){regRecus.remove();regRecus=null;}
super.onStop();
}
private void reconstruire(){
conv.clear();
for(DocumentSnapshot d:envoyes)ajouter(d,d.getString("receiver"));
for(DocumentSnapshot d:recus)ajouter(d,d.getString("sender"));
afficher();
}
private void ajouter(DocumentSnapshot d,String partner){
if(partner==null||partner.equals(moi))return;
if(Boolean.TRUE.equals(d.getBoolean("deleted")))return;
Object h=d.get("hiddenFor");
if(h instanceof List&&((List<?>)h).contains(moi))return;
Timestamp ts=d.getTimestamp("timestamp");if(ts==null)ts=d.getTimestamp("createdAt");
long t=ts==null?0L:ts.toDate().getTime();
Conv c=conv.get(partner);
if(c==null){
c=new Conv();
c.partner=partner;
c.time=0L;
c.texte="";
c.nonLus=0;
conv.put(partner,c);
}
if(!"system".equals(d.getString("type"))&&partner.equals(d.getString("sender"))&&!Boolean.TRUE.equals(d.getBoolean("seen")))c.nonLus++;
if(t>=c.time)c.time=t;
if(!"system".equals(d.getString("type"))&&t>=c.tTexte){c.tTexte=t;
c.time=t;
c.texte=apercu(d);
}
}
private String apercu(DocumentSnapshot d){
String type=d.getString("type");
if("image".equals(type))return "📷 Photo";
if("video".equals(type))return "🎥 Vidéo";
if("audio".equals(type))return "🎤 Message vocal";
if("document".equals(type))return "📄 Document";
String t=d.getString("text");
return t==null?"":t;
}
private void afficher(){
liste.removeAllViews();
List<Conv> l=new ArrayList<>(conv.values());
Collections.sort(l,(x,y)->{boolean px=epingles.contains(x.partner),py=epingles.contains(y.partner);if(px!=py)return px?-1:1;return Long.compare(y.time,x.time);});
for(Conv c:l){
if(!filtre.isEmpty()){
String p=pseudos.get(c.partner);
if(p==null||!p.toLowerCase(Locale.ROOT).contains(filtre))continue;
}liste.addView(ligne(c));
}
}
private LinearLayout ligne(final Conv c){
final LinearLayout wrap=new LinearLayout(this);
wrap.setOrientation(LinearLayout.VERTICAL);
wrap.setVisibility(View.GONE);
LinearLayout.LayoutParams lpWrap=new LinearLayout.LayoutParams(-1,-2);
lpWrap.setMargins(0,0,0,dp(10));
wrap.setLayoutParams(lpWrap);
final LinearLayout row=new LinearLayout(this);
row.setOrientation(LinearLayout.HORIZONTAL);
row.setGravity(Gravity.CENTER_VERTICAL);
row.setPadding(dp(12),dp(12),dp(12),dp(12));
GradientDrawable f=new GradientDrawable();
f.setCornerRadius(dp(14));
f.setColor(Color.rgb(22,28,42));
row.setBackground(f);
row.setElevation(dp(4));
final ImageView av=new ImageView(this);
av.setScaleType(ImageView.ScaleType.CENTER_CROP);
av.setBackgroundColor(Color.rgb(55,70,95));
av.setOutlineProvider(new ViewOutlineProvider(){
@Override
public void getOutline(View v,Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}
});
av.setClipToOutline(true);
anneau(av,false);
anneau(av,false);
row.addView(av,new LinearLayout.LayoutParams(dp(50),dp(50)));
LinearLayout info=new LinearLayout(this);
info.setOrientation(LinearLayout.VERTICAL);
LinearLayout.LayoutParams pi=new LinearLayout.LayoutParams(0,-2,1f);
pi.setMargins(dp(12),0,dp(8),0);
row.addView(info,pi);
final TextView nom=new TextView(this);
nom.setText("…");
nom.setTextColor(Color.WHITE);
nom.setTextSize(16*Theme.facteur(this));
nom.setTypeface(null,Typeface.BOLD);
info.addView(nom);
final TextView apercu=new TextView(this);
apercu.setText(c.texte);
brouillonApercu(c.partner,apercu);
apercu.setTextColor(Color.rgb(150,165,185));
apercu.setTextSize(13*Theme.facteur(this));
apercu.setMaxLines(1);
apercu.setEllipsize(android.text.TextUtils.TruncateAt.END);
info.addView(apercu);
TextView temps=new TextView(this);
temps.setText(tempsEcoule(c.time));
temps.setTextColor(Color.rgb(150,165,185));
temps.setTextSize(12);
row.addView(temps);
if(c.nonLus>=SEUIL_BADGE){
TextView badge=new TextView(this);
badge.setText(c.nonLus>99?"99+":String.valueOf(c.nonLus));
badge.setTextColor(Color.WHITE);
badge.setTextSize(13);
badge.setTypeface(null,Typeface.BOLD);badge.setGravity(Gravity.CENTER);
badge.setPadding(dp(8),dp(2),dp(8),dp(2));
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(12));
g.setColor(Color.rgb(46,180,95));
badge.setBackground(g);
LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);
bp.setMargins(dp(8),0,0,0);
row.addView(badge,bp);
}
row.setOnClickListener(v->{if(modeTransfert){transferer(c.partner);return;}if(modePartage){envoyerLien(c.partner);return;}if(modeTransfert){transferer(c.partner);return;}
Intent i=new Intent(this,ChatActivity.class);
i.putExtra("receiverUid",c.partner);
String p=pseudos.get(c.partner);
i.putExtra("receiverPseudo",p==null?"Utilisateur":p);
startActivity(i);
});
row.setOnLongClickListener(v->{basculerEpingle(c.partner);return true;});
wrap.addView(row);
final LinearLayout boutons=new LinearLayout(this);
boutons.setOrientation(LinearLayout.HORIZONTAL);
boutons.setPadding(0,dp(8),0,0);
boutons.setVisibility(View.GONE);
Button acc=new Button(this);
acc.setText("Accepter");
acc.setAllCaps(false);
acc.setTextColor(Color.WHITE);
acc.setBackgroundColor(Color.rgb(46,180,95));
acc.setOnClickListener(v->changerStatut(c.partner,"accepted"));
boutons.addView(acc,new LinearLayout.LayoutParams(0,dp(44),1f));
Button ref=new Button(this);
ref.setText("Refuser");
ref.setAllCaps(false);
ref.setTextColor(Color.WHITE);
ref.setBackgroundColor(Color.rgb(190,45,55));
ref.setOnClickListener(v->changerStatut(c.partner,"rejected"));
LinearLayout.LayoutParams pr=new LinearLayout.LayoutParams(0,dp(44),1f);
pr.setMargins(dp(8),0,0,0);
boutons.addView(ref,pr);
wrap.addView(boutons);
chargerProfil(c.partner,nom,av);
appliquerEtat(c.partner,wrap,boutons,apercu);
verifierAcces(c.partner,wrap,boutons,apercu);
verifierAmi(c.partner);
return wrap;
}
private void verifierAmi(final String uid){
if(amisAcceptes.contains(uid))return;
String fid=uid.compareTo(moi)<0?uid+"_"+moi:moi+"_"+uid;
db.collection("friend_requests").document(fid).get().addOnSuccessListener(fr->{
if(fr.exists()&&"accepted".equals(fr.getString("status"))&&amisAcceptes.add(uid))afficher();
});
}
private static final java.util.Map<String,String> ETAT_ACCES=new java.util.HashMap<>();
private void appliquerEtat(String uid,LinearLayout wrap,LinearLayout boutons,TextView apercu){
String e=ETAT_ACCES.get(uid);
if(amisAcceptes.contains(uid))e="show";
if(e==null)return;
if("show".equals(e)){
wrap.setVisibility(View.VISIBLE);
boutons.setVisibility(View.GONE);
}else if("pending".equals(e)){
wrap.setVisibility(View.VISIBLE);
boutons.setVisibility(View.VISIBLE);
apercu.setText("✉ veut discuter avec vous");
}else{
wrap.setVisibility(View.GONE);
}
}
private void verifierAcces(final String uid,final LinearLayout wrap,final LinearLayout boutons,final TextView apercu){
String id=uid.compareTo(moi)<0?uid+"_"+moi:moi+"_"+uid;
db.collection("chat_requests").document(id).get().addOnSuccessListener(r->{
String e;
if(!r.exists()){
e="show";
}else{
String st=r.getString("status");
String from=r.getString("from");
if("accepted".equals(st)||moi.equals(from))e="show";
else if("pending".equals(st))e="pending";
else e="hide";
}
ETAT_ACCES.put(uid,e);
appliquerEtat(uid,wrap,boutons,apercu);
});
}
private void changerStatut(String uid,String statut){
String id=uid.compareTo(moi)<0?uid+"_"+moi:moi+"_"+uid;
db.collection("chat_requests").document(id).update("status",statut)
.addOnSuccessListener(v->{ETAT_ACCES.put(uid,"accepted".equals(statut)?"show":"hide");afficher();})
.addOnFailureListener(e->Toast.makeText(this,"Action impossible.",Toast.LENGTH_SHORT).show());
}
private void chargerProfil(final String uid,final TextView nom,final ImageView av){
if(pseudos.containsKey(uid)){
nom.setText(pseudos.get(uid));
av.setImageBitmap(PHOTOS.containsKey(uid)?PHOTOS.get(uid):AvatarUtil.creer(pseudos.get(uid)));
}
db.collection("users").document(uid).get().addOnSuccessListener(us->{
String p=us.getString("pseudo");
String v=p==null?"Utilisateur":p;
pseudos.put(uid,v);
nom.setText(v);
Bitmap bm=decoder(us.getString("photoBase64"));
if(bm!=null)PHOTOS.put(uid,bm);av.setImageBitmap(PHOTOS.containsKey(uid)?PHOTOS.get(uid):AvatarUtil.creer(v));
anneau(av,Statut.enLigne(us));
anneau(av,Statut.enLigne(us));
if(!filtre.isEmpty())afficher();
});
}
private void anneau(ImageView av,boolean on){
av.setPadding(dp(3),dp(3),dp(3),dp(3));
GradientDrawable g=new GradientDrawable();
g.setShape(GradientDrawable.OVAL);
g.setColor(Color.TRANSPARENT);
g.setStroke(dp(3),on?Color.rgb(40,220,125):Color.rgb(55,70,95));
av.setBackground(g);
}
private void envoyerLien(final String destinataire){
if(texteLien==null||db==null)return;
Map<String,Object> m=new HashMap<>();
m.put("sender",moi);
m.put("receiver",destinataire);
m.put("text",texteLien);
m.put("type","text");
m.put("timestamp",Timestamp.now());
m.put("delivered",false);
m.put("seen",false);
m.put("deleted",false);
db.collection("private_messages").add(m)
.addOnSuccessListener(r->{Toast.makeText(this,"Publication partagée.",Toast.LENGTH_SHORT).show();finish();})
.addOnFailureListener(e->Toast.makeText(this,"Partage impossible.",Toast.LENGTH_SHORT).show());
}
private void transferer(final String destinataire){
if(transfertMsgId==null||db==null)return;
String nomDest=pseudos.get(destinataire);
if(nomDest==null)nomDest="cette personne";
new android.app.AlertDialog.Builder(this)
.setTitle("Transférer le message")
.setMessage("Envoyer ce message à "+nomDest+" ?")
.setPositiveButton("Envoyer",(x,w)->executerTransfert(destinataire))
.setNegativeButton("Annuler",null)
.show();
}
private void executerTransfert(final String destinataire){
db.collection("private_messages").document(transfertMsgId).get().addOnSuccessListener(d->{
if(!d.exists()){Toast.makeText(this,"Message introuvable.",Toast.LENGTH_SHORT).show();return;}
Map<String,Object> src=d.getData();
Map<String,Object> m=new HashMap<>();
if(src!=null)m.putAll(src);
m.put("sender",moi);
m.put("receiver",destinataire);
m.put("timestamp",Timestamp.now());
m.put("delivered",false);
m.put("seen",false);
m.put("deleted",false);
m.put("transfere",true);
m.remove("hiddenFor");
m.remove("reactions");
m.remove("replyPreview");
m.remove("edited");
m.remove("editedAt");
m.remove("deletedAt");
db.collection("private_messages").add(m)
.addOnSuccessListener(r->{Toast.makeText(this,"Message transféré.",Toast.LENGTH_SHORT).show();finish();})
.addOnFailureListener(e->Toast.makeText(this,"Transfert impossible.",Toast.LENGTH_SHORT).show());
}).addOnFailureListener(e->Toast.makeText(this,"Transfert impossible.",Toast.LENGTH_SHORT).show());
}
private void basculerEpingle(String uid){
if(epingles.contains(uid))epingles.remove(uid);else epingles.add(uid);
getSharedPreferences("tchadly_epingles",MODE_PRIVATE).edit().putStringSet("uids",new java.util.HashSet<>(epingles)).apply();
Toast.makeText(this,epingles.contains(uid)?"Conversation épinglée.":"Épingle retirée.",Toast.LENGTH_SHORT).show();
afficher();
}
private String tempsEcoule(long ms){
if(ms<=0L)return "";
long s=(System.currentTimeMillis()-ms)/1000L;
if(s<60L)return "maintenant";
long min=s/60L;
if(min<60L)return min+"min";
long h=min/60L;
if(h<24L)return h+"h";
long j=h/24L;
if(j<7L)return j+"j";
if(j<364L)return (j/7L)+"semaine";
return Math.max(1L,j/365L)+"an";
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
private int dp(int v){
return(int)(v*getResources().getDisplayMetrics().density+0.5f);
}
private void brouillonApercu(String uid,TextView v){
String b=getSharedPreferences("tchadly_brouillons",MODE_PRIVATE).getString(uid,"");
if(b!=null&&!b.trim().isEmpty()){
v.setText("Brouillon : "+b.trim());
v.setTextColor(Color.rgb(230,60,60));
}
}
}
