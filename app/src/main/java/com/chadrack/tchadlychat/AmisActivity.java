package com.chadrack.tchadlychat;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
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
public class AmisActivity extends Activity{
private String moi;
private FirebaseFirestore db;
private LinearLayout liste;
private EditText recherche;
private String filtre="";
private List<DocumentSnapshot> users=new ArrayList<>();
private List<DocumentSnapshot> reqEnvoyees=new ArrayList<>();
private List<DocumentSnapshot> reqRecues=new ArrayList<>();
private ListenerRegistration regUsers,regEnvoyees,regRecues;
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null){finish();return;}
moi=u.getUid();
db=FirebaseFirestore.getInstance();
Theme.appliquerFond(this);
LinearLayout col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setBackgroundColor(Color.rgb(10,14,28));
LinearLayout entete=new LinearLayout(this);
entete.setOrientation(LinearLayout.HORIZONTAL);
entete.setGravity(Gravity.CENTER_VERTICAL);
entete.setPadding(dp(18),dp(14),dp(18),dp(14));
GradientDrawable deg=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{Color.rgb(90,0,230),Color.rgb(130,20,245)});
entete.setBackground(deg);
TextView marque=new TextView(this);
marque.setText("TchadlyChat");
marque.setTextColor(Color.WHITE);
marque.setTextSize(22);
marque.setTypeface(null,Typeface.BOLD);
entete.addView(marque,new LinearLayout.LayoutParams(0,-2,1f));
TextView addIcon=new TextView(this);
addIcon.setText("👤+");
addIcon.setTextSize(22);
addIcon.setTextColor(Color.WHITE);
addIcon.setPadding(dp(8),0,0,0);
addIcon.setOnClickListener(v->recherche.requestFocus());
entete.addView(addIcon);
col.addView(entete);
LinearLayout titreBloc=new LinearLayout(this);
titreBloc.setOrientation(LinearLayout.VERTICAL);
titreBloc.setPadding(dp(20),dp(16),dp(20),0);
TextView titre=new TextView(this);
titre.setText("👥  Amis");
titre.setTextColor(Color.WHITE);
titre.setTextSize(20);
titre.setTypeface(null,Typeface.BOLD);
titre.setPadding(0,0,0,dp(6));
titreBloc.addView(titre,new LinearLayout.LayoutParams(-2,-2));
View souligne=new View(this);
souligne.setBackgroundColor(Color.rgb(200,60,255));
titreBloc.addView(souligne,new LinearLayout.LayoutParams(dp(60),dp(3)));
col.addView(titreBloc);
recherche=new EditText(this);
recherche.setHint("Rechercher un utilisateur...");
recherche.setHintTextColor(Color.rgb(150,150,200));
recherche.setTextColor(Color.WHITE);
recherche.setSingleLine(true);
GradientDrawable fondRech=new GradientDrawable();
fondRech.setCornerRadius(dp(26));
fondRech.setColor(Color.rgb(30,36,60));
recherche.setBackground(fondRech);
recherche.setPadding(dp(18),0,dp(18),0);
recherche.addTextChangedListener(new TextWatcher(){
@Override public void beforeTextChanged(CharSequence s,int st,int c,int a){}
@Override public void onTextChanged(CharSequence s,int st,int bf,int c){filtre=s.toString().trim().toLowerCase(Locale.ROOT);afficher();}
@Override public void afterTextChanged(Editable s){}
});
LinearLayout.LayoutParams lpR=new LinearLayout.LayoutParams(-1,dp(50));
lpR.setMargins(dp(16),dp(14),dp(16),dp(6));
col.addView(recherche,lpR);
ScrollView sv=new ScrollView(this);
liste=new LinearLayout(this);
liste.setOrientation(LinearLayout.VERTICAL);
liste.setPadding(dp(14),dp(6),dp(14),dp(90));
sv.addView(liste);
col.addView(sv,new LinearLayout.LayoutParams(-1,0,1f));
setContentView(col);
BarreNav.ajouter(this,BarreNav.GROUPES);
}
@Override
protected void onStart(){
super.onStart();
regUsers=db.collection("users").addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
users=s.getDocuments();
afficher();
});
regEnvoyees=db.collection("friend_requests").whereEqualTo("from",moi).addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
reqEnvoyees=s.getDocuments();
afficher();
});
regRecues=db.collection("friend_requests").whereEqualTo("to",moi).addSnapshotListener((s,e)->{
if(e!=null||s==null)return;
reqRecues=s.getDocuments();
afficher();
});
}
@Override
protected void onStop(){
if(regUsers!=null){regUsers.remove();regUsers=null;}
if(regEnvoyees!=null){regEnvoyees.remove();regEnvoyees=null;}
if(regRecues!=null){regRecues.remove();regRecues=null;}
super.onStop();
}
private void afficher(){
if(liste==null)return;
liste.removeAllViews();
List<DocumentSnapshot> recues=new ArrayList<>();
for(DocumentSnapshot d:reqRecues)if("pending".equals(d.getString("status")))recues.add(d);
if(!recues.isEmpty()){
ajouterTitre("Demandes reçues ("+recues.size()+")");
for(DocumentSnapshot d:recues)liste.addView(carteDemande(d));
}
ajouterTitre("Utilisateurs");
List<DocumentSnapshot> l=new ArrayList<>();
for(DocumentSnapshot u:users){
String uid=u.getId();
if(uid.equals(moi))continue;
String e=etatAvec(uid);
if("recue".equals(e)||"amis".equals(e))continue;
if(!filtre.isEmpty()&&!pseudoDe(u).toLowerCase(Locale.ROOT).contains(filtre))continue;
l.add(u);
}
Collections.sort(l,(x,y)->{
boolean ox=Statut.enLigne(x),oy=Statut.enLigne(y);
if(ox!=oy)return ox?-1:1;
return pseudoDe(x).compareToIgnoreCase(pseudoDe(y));
});
if(l.isEmpty()){
liste.addView(texte("Aucun utilisateur.",14,false,Color.rgb(150,165,190)));
return;
}
for(DocumentSnapshot u:l)liste.addView(ligneUtilisateur(u));
}
private LinearLayout ligneUtilisateur(final DocumentSnapshot u){
final String uid=u.getId();
final String pseudo=pseudoDe(u);
String etat=etatAvec(uid);
LinearLayout row=new LinearLayout(this);
row.setOrientation(LinearLayout.HORIZONTAL);
row.setGravity(Gravity.CENTER_VERTICAL);
row.setPadding(dp(12),dp(12),dp(12),dp(12));
row.setBackground(fondCarte(Color.rgb(20,26,44)));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,0,0,dp(10));
row.setLayoutParams(lp);
row.addView(avatar(u,pseudo),new LinearLayout.LayoutParams(dp(52),dp(52)));
LinearLayout info=new LinearLayout(this);
info.setOrientation(LinearLayout.VERTICAL);
info.setPadding(dp(12),0,dp(8),0);
info.addView(texte(pseudo,16,true,Color.WHITE));
String statut=Statut.texte(u);
boolean on=Statut.enLigne(u);
if(statut!=null&&!statut.isEmpty()){
info.addView(texte((on?"● ":"")+statut,12,false,on?Color.rgb(40,220,125):Color.rgb(150,165,190)));
}
row.addView(info,new LinearLayout.LayoutParams(0,-2,1f));
Button b;
if("amis".equals(etat)){
b=bouton("✓ Amis",Color.rgb(50,60,85));
b.setEnabled(false);
}else if("envoyee".equals(etat)){
b=bouton("Annuler",Color.rgb(70,80,100));
b.setOnClickListener(v->annulerDemande(uid));
}else{
b=bouton("Ajouter",Color.rgb(0,122,255));
b.setOnClickListener(v->envoyerDemande(uid));
}
row.addView(b,new LinearLayout.LayoutParams(dp(112),dp(40)));
row.setOnClickListener(v->{
Intent i=new Intent(this,ProfilUtilisateurActivity.class);
i.putExtra("uid",uid);
i.putExtra("pseudo",pseudo);
startActivity(i);
});
return row;
}
private LinearLayout carteDemande(final DocumentSnapshot d){
String from=d.getString("from");
DocumentSnapshot prof=trouverUser(from);
String pseudo=prof==null?"Utilisateur":pseudoDe(prof);
LinearLayout carte=new LinearLayout(this);
carte.setOrientation(LinearLayout.VERTICAL);
carte.setPadding(dp(12),dp(12),dp(12),dp(12));
carte.setBackground(fondCarte(Color.rgb(28,22,50)));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,0,0,dp(10));
carte.setLayoutParams(lp);
LinearLayout haut=new LinearLayout(this);
haut.setOrientation(LinearLayout.HORIZONTAL);
haut.setGravity(Gravity.CENTER_VERTICAL);
haut.addView(avatar(prof,pseudo),new LinearLayout.LayoutParams(dp(52),dp(52)));
LinearLayout info=new LinearLayout(this);
info.setOrientation(LinearLayout.VERTICAL);
info.setPadding(dp(12),0,0,0);
info.addView(texte(pseudo,16,true,Color.WHITE));
info.addView(texte("Souhaite devenir votre ami",12,false,Color.rgb(170,150,220)));
haut.addView(info,new LinearLayout.LayoutParams(0,-2,1f));
carte.addView(haut);
LinearLayout boutons=new LinearLayout(this);
boutons.setPadding(0,dp(10),0,0);
Button acc=bouton("✔ Accepter",Color.rgb(46,180,95));
acc.setOnClickListener(v->accepter(d));
boutons.addView(acc,new LinearLayout.LayoutParams(0,dp(40),1f));
Button ref=bouton("✖ Refuser",Color.rgb(190,45,55));
ref.setOnClickListener(v->refuser(d));
LinearLayout.LayoutParams pr=new LinearLayout.LayoutParams(0,dp(40),1f);
pr.setMargins(dp(8),0,0,0);
boutons.addView(ref,pr);
carte.addView(boutons);
return carte;
}
private String etatAvec(String uid){
for(DocumentSnapshot d:reqEnvoyees)if(uid.equals(d.getString("to")))return "accepted".equals(d.getString("status"))?"amis":"envoyee";
for(DocumentSnapshot d:reqRecues)if(uid.equals(d.getString("from")))return "accepted".equals(d.getString("status"))?"amis":"recue";
return "aucun";
}
private void envoyerDemande(final String uid){
Map<String,Object> m=new HashMap<>();
m.put("from",moi);
m.put("to",uid);
m.put("status","pending");
m.put("createdAt",Timestamp.now());
db.collection("friend_requests").document(idPaire(moi,uid)).set(m)
.addOnSuccessListener(v->{toast("Demande envoyée.");NotifAmi.envoyer(uid);})
.addOnFailureListener(e->toast("Demande impossible."));
}
private void annulerDemande(String uid){
db.collection("friend_requests").document(idPaire(moi,uid)).delete()
.addOnSuccessListener(v->toast("Demande annulée."))
.addOnFailureListener(e->toast("Annulation impossible."));
}
private void accepter(final DocumentSnapshot d){
db.collection("friend_requests").document(d.getId()).update("status","accepted")
.addOnSuccessListener(v->creerConversationAmi(d))
.addOnFailureListener(e->toast("Action impossible."));
}
private void refuser(DocumentSnapshot d){
db.collection("friend_requests").document(d.getId()).delete()
.addOnSuccessListener(v->toast("Demande refusée."))
.addOnFailureListener(e->toast("Action impossible."));
}
private void creerConversationAmi(DocumentSnapshot d){
String autre=d.getString("from");
if(autre==null)return;
Map<String,Object> m=new HashMap<>();
m.put("sender",moi);
m.put("receiver",autre);
m.put("type","system");
m.put("text","Vous pouvez commencer à discuter");
m.put("timestamp",Timestamp.now());
m.put("delivered",false);
m.put("seen",false);
m.put("deleted",false);
m.put("cache",false);
db.collection("private_messages").document("sys_"+d.getId()).set(m)
.addOnSuccessListener(v->toast("Ami ajouté."))
.addOnFailureListener(e->toast("Conversation impossible."));
}
private void toast(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
private String idPaire(String a,String b){return a.compareTo(b)<0?a+"_"+b:b+"_"+a;}
private String pseudoDe(DocumentSnapshot d){
String p=d.getString("pseudo");
return p==null||p.trim().isEmpty()?"Utilisateur":p;
}
private DocumentSnapshot trouverUser(String uid){
if(uid==null)return null;
for(DocumentSnapshot d:users)if(uid.equals(d.getId()))return d;
return null;
}
private void ajouterTitre(String t){
TextView v=texte(t,15,true,Color.rgb(200,190,240));
v.setPadding(dp(4),dp(12),0,dp(8));
liste.addView(v);
}
private TextView texte(String t,int size,boolean gras,int couleur){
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
b.setTextSize(13);
b.setTypeface(null,Typeface.BOLD);
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(12));
g.setColor(couleur);
b.setBackground(g);
return b;
}
private GradientDrawable fondCarte(int c){
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(18));
g.setColor(c);
return g;
}
private ImageView avatar(DocumentSnapshot d,String pseudo){
ImageView av=new ImageView(this);
av.setScaleType(ImageView.ScaleType.CENTER_CROP);
Bitmap bm=decoder(d==null?null:d.getString("photoBase64"));
av.setImageBitmap(bm!=null?bm:AvatarUtil.creer(pseudo));
av.setOutlineProvider(new ViewOutlineProvider(){
@Override public void getOutline(View v,Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}
});
av.setClipToOutline(true);
return av;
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
}
