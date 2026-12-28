package com.chadrack.tchadlychat;
import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Gravity;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.Locale;
public class CallActivity extends Activity{
private static final int REQ_PERMS=4001;
private String callId,channel,type,peerName,role,peerUid,peerPhoto;
private boolean isVideo;
private FirebaseFirestore db;
private TextView statusText,chronoView,btnMute,btnCam,btnSpeaker;
private FrameLayout remoteContainer,localContainer;
private LinearLayout centreVideo;
private final Handler handler=new Handler(Looper.getMainLooper());
private long debutAppel=0L;
private final CallService.Ecouteur ecoute=new CallService.Ecouteur(){
@Override public void surEtat(String t){if(statusText!=null)statusText.setText(t);}
@Override public void surConnecte(long debutMs){
if(centreVideo!=null)centreVideo.setVisibility(View.GONE);
demarrerChrono(debutMs);
}
@Override public void surPret(){brancherVideos();}
@Override public void surDistant(int uid){brancherVideos();}
@Override public void surFin(String message){toast(message);finish();}
};
private final Runnable chronoTick=new Runnable(){
@Override public void run(){
if(debutAppel>0&&chronoView!=null){
long s=(System.currentTimeMillis()-debutAppel)/1000L;
long h=s/3600L,m=(s%3600L)/60L,sec=s%60L;
chronoView.setText(isVideo||h>0
?String.format(Locale.ROOT,"%02d:%02d:%02d",h,m,sec)
:String.format(Locale.ROOT,"%02d:%02d",m,sec));
handler.postDelayed(this,1000L);
}
}
};
@Override protected void onCreate(Bundle b){
super.onCreate(b);
db=FirebaseFirestore.getInstance();
Intent i=getIntent();
if(i.getStringExtra("callId")==null&&CallService.actif())i=CallService.intentRetour(this);
callId=i.getStringExtra("callId");
channel=i.getStringExtra("channel");
type=i.getStringExtra("type");
peerName=i.getStringExtra("peerName");
role=i.getStringExtra("role");
peerUid=i.getStringExtra("peerUid");
peerPhoto=i.getStringExtra("peerPhoto");
if(callId==null||channel==null){finish();return;}
isVideo="video".equals(type);
if(peerName==null||peerName.trim().isEmpty())peerName="Utilisateur";
if(FirebaseAuth.getInstance().getCurrentUser()==null){finish();return;}
construireUi();
if(CallService.enCours(callId)){attacherService();return;}
String[] besoins=isVideo
?new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA}
:new String[]{Manifest.permission.RECORD_AUDIO};
boolean ok=true;
for(String p:besoins)if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)ok=false;
if(ok)lancerAppel();else requestPermissions(besoins,REQ_PERMS);
}
@Override public void onRequestPermissionsResult(int rc,String[] perms,int[] res){
super.onRequestPermissionsResult(rc,perms,res);
if(rc!=REQ_PERMS)return;
boolean ok=res.length>0;
for(int r:res)if(r!=PackageManager.PERMISSION_GRANTED)ok=false;
if(ok){lancerAppel();return;}
toast("Autorisation du micro ou de la caméra refusée.");
db.collection("calls").document(callId).update("status","ended","endedAt",Timestamp.now());
finish();
}
private void lancerAppel(){
CallService.demarrer(this,callId,channel,type,peerName,peerUid,role);
attacherService();
}
private void attacherService(){
CallService.attacher(ecoute);
if(statusText!=null){
String e=CallService.etat();
statusText.setText(e.isEmpty()?"Appel en cours...":e);
}
if(CallService.debut()>0)demarrerChrono(CallService.debut());
if(btnMute!=null)btnMute.setText(CallService.muet()?"🔇":"🎤");
if(btnCam!=null)btnCam.setText(CallService.cameraCoupee()?"🚫":"🎥");
if(btnSpeaker!=null)btnSpeaker.setText(CallService.hautParleur()?"🔊":"🔈");
brancherVideos();
}
private void brancherVideos(){
if(!isVideo||!CallService.pret()||localContainer==null||remoteContainer==null)return;
SurfaceView local=new SurfaceView(this);
local.setZOrderMediaOverlay(true);
localContainer.removeAllViews();
localContainer.addView(local);
CallService.previewLocal(local);
int uid=CallService.uidDistant();
if(uid!=0){
SurfaceView rv=new SurfaceView(this);
remoteContainer.removeAllViews();
remoteContainer.addView(rv);
CallService.distant(rv,uid);
}
}
private void demarrerChrono(long d){
if(debutAppel>0||d<=0)return;
debutAppel=d;
handler.post(chronoTick);
}
private void arreterChrono(){
debutAppel=0L;
handler.removeCallbacks(chronoTick);
}
private void reduire(){
finish();
}
@Override public void onBackPressed(){reduire();}
@Override protected void onUserLeaveHint(){
super.onUserLeaveHint();
CallService.siQuitteApp(this);
}
@Override protected void onResume(){
super.onResume();
CallOverlay.cacher();
}
@Override protected void onDestroy(){
CallService.detacher(ecoute);
arreterChrono();
super.onDestroy();
}
public static void basculerMuetDepuisOverlay(){CallService.basculerMuet();}
public static void raccrocherDepuisOverlay(){CallService.terminer(true,"Appel terminé.");}
private void construireUi(){
if(isVideo)construireUiVideo();else construireUiAudio();
}
private void construireUiAudio(){
FrameLayout root=new FrameLayout(this);
root.setBackgroundColor(Color.rgb(8,10,24));
remoteContainer=new FrameLayout(this);
root.addView(remoteContainer,new FrameLayout.LayoutParams(-1,-1));
LinearLayout col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setGravity(Gravity.CENTER_HORIZONTAL);
TextView retour=new TextView(this);
retour.setText("⬅️");
retour.setTextColor(Color.WHITE);
retour.setTextSize(20);
retour.setTypeface(null,Typeface.BOLD);
retour.setBackgroundColor(Color.rgb(90,0,230));
retour.setPadding(dp(16),dp(14),dp(16),dp(14));
retour.setOnClickListener(v->reduire());
col.addView(retour,new LinearLayout.LayoutParams(-1,-2));
FrameLayout cadre=new FrameLayout(this);
GradientDrawable anneau=new GradientDrawable();
anneau.setShape(GradientDrawable.OVAL);
anneau.setColor(Color.rgb(18,24,40));
anneau.setStroke(dp(3),Color.rgb(124,58,237));
cadre.setBackground(anneau);
ImageView photo=new ImageView(this);
photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
photo.setOutlineProvider(rond());
photo.setClipToOutline(true);
Bitmap bm=null;
if(peerPhoto!=null&&!peerPhoto.isEmpty()){
try{byte[] bt=Base64.decode(peerPhoto,Base64.DEFAULT);bm=BitmapFactory.decodeByteArray(bt,0,bt.length);}catch(Exception ignored){}
}
photo.setImageBitmap(bm!=null?bm:AvatarUtil.creer(peerName));
cadre.addView(photo,new FrameLayout.LayoutParams(dp(170),dp(170),Gravity.CENTER));
TextView badge=new TextView(this);
badge.setText("🔊");
badge.setTextSize(20);
badge.setGravity(Gravity.CENTER);
badge.setBackground(fond(Color.rgb(124,58,237),24));
cadre.addView(badge,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.BOTTOM|Gravity.END));
LinearLayout.LayoutParams lpCadre=new LinearLayout.LayoutParams(dp(190),dp(190));
lpCadre.topMargin=dp(70);
col.addView(cadre,lpCadre);
TextView titre=new TextView(this);
titre.setText(peerName);
titre.setTextColor(Color.WHITE);
titre.setTextSize(30);
titre.setTypeface(null,Typeface.BOLD);
titre.setGravity(Gravity.CENTER);
LinearLayout.LayoutParams lpTitre=new LinearLayout.LayoutParams(-1,-2);
lpTitre.topMargin=dp(28);
col.addView(titre,lpTitre);
statusText=new TextView(this);
statusText.setText("Appel en cours...");
statusText.setTextColor(Color.rgb(200,200,215));
statusText.setTextSize(17);
statusText.setGravity(Gravity.CENTER);
LinearLayout.LayoutParams lpStatus=new LinearLayout.LayoutParams(-1,-2);
lpStatus.topMargin=dp(8);
col.addView(statusText,lpStatus);
chronoView=new TextView(this);
chronoView.setText("00:00");
chronoView.setTextColor(Color.WHITE);
chronoView.setTextSize(18);
chronoView.setTypeface(null,Typeface.BOLD);
chronoView.setGravity(Gravity.CENTER);
chronoView.setPadding(dp(20),dp(10),dp(20),dp(10));
chronoView.setBackground(fond(Color.rgb(30,28,60),24));
LinearLayout.LayoutParams lpChrono=new LinearLayout.LayoutParams(-2,-2);
lpChrono.topMargin=dp(16);
lpChrono.gravity=Gravity.CENTER_HORIZONTAL;
col.addView(chronoView,lpChrono);
View ondes=new View(this);
ondes.setBackground(fond(Color.rgb(110,60,240),3));
LinearLayout.LayoutParams lpOndes=new LinearLayout.LayoutParams(dp(260),dp(4));
lpOndes.topMargin=dp(36);
col.addView(ondes,lpOndes);
LinearLayout barre=new LinearLayout(this);
barre.setOrientation(LinearLayout.HORIZONTAL);
barre.setGravity(Gravity.CENTER);
btnMute=bouton("🎤",Color.rgb(40,48,70),()->{
CallService.basculerMuet();
btnMute.setText(CallService.muet()?"🔇":"🎤");
});
barre.addView(btnMute);
btnSpeaker=bouton("🔊",Color.rgb(40,48,70),()->{
CallService.basculerHautParleur();
btnSpeaker.setText(CallService.hautParleur()?"🔊":"🔈");
});
barre.addView(btnSpeaker);
barre.addView(bouton("🔊+",Color.rgb(40,48,70),()->CallService.augmenterVolume()));
barre.addView(bouton("📞",Color.rgb(230,40,50),()->CallService.terminer(true,"Appel terminé.")));
LinearLayout.LayoutParams lpBarre=new LinearLayout.LayoutParams(-1,-2);
lpBarre.topMargin=dp(40);
col.addView(barre,lpBarre);
root.addView(col,new FrameLayout.LayoutParams(-1,-1));
setContentView(root);
}
private void construireUiVideo(){
FrameLayout root=new FrameLayout(this);
root.setBackgroundColor(Color.rgb(17,20,30));
remoteContainer=new FrameLayout(this);
root.addView(remoteContainer,new FrameLayout.LayoutParams(-1,-1));
LinearLayout centre=new LinearLayout(this);
centre.setOrientation(LinearLayout.VERTICAL);
centre.setGravity(Gravity.CENTER);
TextView t1=new TextView(this);
t1.setText("Appel vidéo\n"+peerName);
t1.setTextColor(Color.WHITE);
t1.setTextSize(26);
t1.setTypeface(null,Typeface.BOLD);
t1.setGravity(Gravity.CENTER);
centre.addView(t1,new LinearLayout.LayoutParams(-1,-2));
statusText=new TextView(this);
statusText.setText("Appel en cours...");
statusText.setTextColor(Color.rgb(200,200,215));
statusText.setTextSize(17);
statusText.setGravity(Gravity.CENTER);
LinearLayout.LayoutParams lpS=new LinearLayout.LayoutParams(-1,-2);
lpS.topMargin=dp(28);
centre.addView(statusText,lpS);
centreVideo=centre;
root.addView(centre,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
LinearLayout entete=new LinearLayout(this);
entete.setOrientation(LinearLayout.HORIZONTAL);
entete.setGravity(Gravity.CENTER_VERTICAL);
entete.setPadding(dp(8),dp(14),dp(16),dp(14));
entete.setBackgroundColor(Color.rgb(90,0,230));
TextView retour=new TextView(this);
retour.setText("⬅️");
retour.setTextColor(Color.WHITE);
retour.setTextSize(26);
retour.setPadding(dp(8),0,dp(20),0);
retour.setOnClickListener(v->reduire());
entete.addView(retour);
root.addView(entete,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
LinearLayout pill=new LinearLayout(this);
pill.setOrientation(LinearLayout.HORIZONTAL);
pill.setGravity(Gravity.CENTER_VERTICAL);
pill.setPadding(dp(14),dp(10),dp(18),dp(10));
pill.setBackground(fond(Color.argb(190,30,30,40),24));
TextView ic=new TextView(this);
ic.setText("🎥");
ic.setTextSize(20);
ic.setPadding(0,0,dp(10),0);
pill.addView(ic);
View point=new View(this);
point.setBackground(fond(Color.rgb(40,220,110),5));
pill.addView(point,new LinearLayout.LayoutParams(dp(10),dp(10)));
LinearLayout colPill=new LinearLayout(this);
colPill.setOrientation(LinearLayout.VERTICAL);
colPill.setPadding(dp(10),0,0,0);
TextView nomPill=new TextView(this);
nomPill.setText(peerName);
nomPill.setTextColor(Color.WHITE);
nomPill.setTextSize(17);
nomPill.setTypeface(null,Typeface.BOLD);
colPill.addView(nomPill);
chronoView=new TextView(this);
chronoView.setText("00:00:00");
chronoView.setTextColor(Color.WHITE);
chronoView.setTextSize(15);
colPill.addView(chronoView);
pill.addView(colPill);
FrameLayout.LayoutParams lpP=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);lpP.setMargins(dp(14),dp(84),0,0);root.addView(pill,lpP);
localContainer=new FrameLayout(this);
GradientDrawable cadreL=new GradientDrawable();
cadreL.setCornerRadius(dp(16));
cadreL.setColor(Color.rgb(20,24,36));
cadreL.setStroke(dp(2),Color.WHITE);
localContainer.setBackground(cadreL);
localContainer.setOutlineProvider(new ViewOutlineProvider(){
@Override public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(16));}
});
localContainer.setClipToOutline(true);
FrameLayout.LayoutParams lpL=new FrameLayout.LayoutParams(dp(120),dp(160),Gravity.TOP|Gravity.END);
lpL.setMargins(0,dp(84),dp(16),0);
root.addView(localContainer,lpL);
LinearLayout barre=new LinearLayout(this);
barre.setOrientation(LinearLayout.HORIZONTAL);
barre.setGravity(Gravity.CENTER);
barre.setPadding(0,dp(10),0,dp(10));
final TextView cMute=cercle("🎤",Color.rgb(40,40,60));
btnMute=cMute;
cMute.setOnClickListener(v->{
CallService.basculerMuet();
cMute.setText(CallService.muet()?"🔇":"🎤");
});
barre.addView(bloc(cMute,etiquette("Muet")));
final TextView cCam=cercle("🎥",Color.rgb(40,40,60));
final TextView lCam=etiquette("Arrêter vidéo");
btnCam=cCam;
cCam.setOnClickListener(v->{
CallService.basculerCamera();
localContainer.setVisibility(CallService.cameraCoupee()?View.GONE:View.VISIBLE);
cCam.setText(CallService.cameraCoupee()?"🚫":"🎥");
lCam.setText(CallService.cameraCoupee()?"Démarrer vidéo":"Arrêter vidéo");
});
barre.addView(bloc(cCam,lCam));
TextView cFlip=cercle("🔄",Color.rgb(40,40,60));
cFlip.setOnClickListener(v->CallService.retournerCamera());
barre.addView(bloc(cFlip,etiquette("Caméra inversée")));
TextView cFin=cercle("📞",Color.rgb(220,40,50));
cFin.setOnClickListener(v->CallService.terminer(true,"Appel terminé."));
barre.addView(bloc(cFin,etiquette("Raccrocher")));
root.addView(barre,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
setContentView(root);
}
private TextView cercle(String icone,int couleur){
TextView c=new TextView(this);
c.setText(icone);
c.setTextSize(24);
c.setGravity(Gravity.CENTER);
GradientDrawable rond=new GradientDrawable();
rond.setShape(GradientDrawable.OVAL);
rond.setColor(couleur);
c.setBackground(rond);
return c;
}
private TextView etiquette(String t){
TextView l=new TextView(this);
l.setText(t);
l.setTextColor(Color.WHITE);
l.setTextSize(13);
l.setGravity(Gravity.CENTER);
l.setTypeface(null,Typeface.BOLD);
return l;
}
private LinearLayout bloc(TextView c,TextView l){
LinearLayout b=new LinearLayout(this);
b.setOrientation(LinearLayout.VERTICAL);
b.setGravity(Gravity.CENTER_HORIZONTAL);
b.addView(c,new LinearLayout.LayoutParams(dp(70),dp(70)));
LinearLayout.LayoutParams lpL=new LinearLayout.LayoutParams(-1,-2);
lpL.topMargin=dp(6);
b.addView(l,lpL);
LinearLayout.LayoutParams lpB=new LinearLayout.LayoutParams(0,-2,1f);
lpB.setMargins(dp(4),0,dp(4),0);
b.setLayoutParams(lpB);
return b;
}
private TextView bouton(String texte,int couleur,Runnable action){
TextView b=new TextView(this);
b.setText(texte);
b.setTextSize(22);
b.setTextColor(Color.WHITE);
b.setGravity(Gravity.CENTER);
GradientDrawable rond=new GradientDrawable();
rond.setShape(GradientDrawable.OVAL);
rond.setColor(couleur);
b.setBackground(rond);
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(60),dp(60));
p.setMargins(dp(10),0,dp(10),0);
b.setLayoutParams(p);
b.setOnClickListener(v->action.run());
return b;
}
private GradientDrawable fond(int c,int rayon){
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(rayon));
g.setColor(c);
return g;
}
private ViewOutlineProvider rond(){
return new ViewOutlineProvider(){
@Override public void getOutline(View v,Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}
};
}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
private void toast(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
}
