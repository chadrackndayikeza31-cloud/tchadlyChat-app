package com.chadrack.tchadlychat;import android.Manifest;import android.app.Activity;
import android.view.View;
import android.widget.ImageView;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.HashMap;
import java.util.Map;
import io.agora.rtc2.Constants;
import io.agora.rtc2.IRtcEngineEventHandler;
import io.agora.rtc2.RtcEngine;
import io.agora.rtc2.RtcEngineConfig;
import io.agora.rtc2.video.VideoCanvas;
public class CallActivity extends Activity{
private static final int REQ_PERMS=4001;
private static final long RING_TIMEOUT=45000L;
private static final String CALL_TOKEN_URL="https://tchadlychat-server.onrender.com/call-token";
private String callId,channel,type,peerName,role,myUid;
private String peerUid;
private String lastStatus="ringing";
private boolean isVideo,joined=false,finishing=false,muted=false,camOff=false,speaker=true;
private RtcEngine engine;
private FirebaseFirestore db;
private ListenerRegistration listener;
private FrameLayout remoteContainer,localContainer;
private TextView statusText,btnMute,btnSpeaker,btnCam;
private final Handler handler=new Handler(Looper.getMainLooper());
private final Runnable ringTimeout=()->{
if(!"ringing".equals(lastStatus))return;
db.collection("calls").document(callId).update("status","missed","endedAt",Timestamp.now())
.addOnSuccessListener(v->{envoyerMessageManque();terminer(false);})
.addOnFailureListener(e->terminer(false));
};
private final IRtcEngineEventHandler evenements=new IRtcEngineEventHandler(){
@Override
public void onJoinChannelSuccess(String ch,int uid,int elapsed){
runOnUiThread(()->statusText.setText("En attente de l'autre personne..."));
}
@Override
public void onUserJoined(int uid,int elapsed){
runOnUiThread(()->{
statusText.setText("En communication");
CallService.demarrer(CallActivity.this,peerName,System.currentTimeMillis());
if(centreVideo!=null)centreVideo.setVisibility(View.GONE);
demarrerChrono();
if(isVideo&&engine!=null){
SurfaceView rv=new SurfaceView(CallActivity.this);
remoteContainer.removeAllViews();
remoteContainer.addView(rv);
engine.setupRemoteVideo(new VideoCanvas(rv,Constants.RENDER_MODE_HIDDEN,uid));
}
});
}
@Override
public void onUserOffline(int uid,int reason){
runOnUiThread(()->terminer(true));
}
};
@Override
protected void onCreate(Bundle savedInstanceState){
super.onCreate(savedInstanceState);
Intent i=getIntent();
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
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null){finish();return;}
myUid=u.getUid();
db=FirebaseFirestore.getInstance();
if("callee".equals(role))db.collection("calls").document(callId).update("status","accepted");
construireUi();
String[] besoins=isVideo
?new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA}
:new String[]{Manifest.permission.RECORD_AUDIO};
boolean ok=true;
for(String p:besoins){if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)ok=false;}
if(ok)demarrerEcoute();else requestPermissions(besoins,REQ_PERMS);
if("caller".equals(role))handler.postDelayed(ringTimeout,RING_TIMEOUT);
}
@Override
public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){
super.onRequestPermissionsResult(requestCode,permissions,results);
if(requestCode!=REQ_PERMS)return;
boolean ok=results.length>0;
for(int r:results){if(r!=PackageManager.PERMISSION_GRANTED)ok=false;}
if(ok)demarrerEcoute();
else{toast("Autorisation du micro ou de la caméra refusée.");terminer(true);}
}
private void demarrerEcoute(){
if(listener!=null)return;
listener=db.collection("calls").document(callId).addSnapshotListener((snap,e)->{
if(e!=null||snap==null||!snap.exists())return;
String st=snap.getString("status");
if(st==null)return;
lastStatus=st;
if("accepted".equals(st)){
if(!joined)rejoindre();
}else if("rejected".equals(st)){
toast("Appel refusé.");terminer(false);
}else if("ended".equals(st)){
toast("Appel terminé.");terminer(false);
}else if("missed".equals(st)){
toast("Pas de réponse.");terminer(false);
}
});
}
private void rejoindre(){
joined=true;
statusText.setText("Connexion...");
new Thread(()->{
try{
final JSONObject r=obtenirToken();
runOnUiThread(()->initialiserMoteur(r.optString("appId"),r.optString("token")));
}catch(Exception e){
runOnUiThread(()->{toast("Connexion impossible.");terminer(true);});
}
}).start();
}
private JSONObject obtenirToken()throws Exception{
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null)throw new Exception("Utilisateur non connecté");
String idToken=Tasks.await(u.getIdToken(false),20,TimeUnit.SECONDS).getToken();
JSONObject body=new JSONObject();
body.put("channel",channel);
byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
HttpURLConnection c=(HttpURLConnection)new URL(CALL_TOKEN_URL).openConnection();
try{
c.setRequestMethod("POST");
c.setConnectTimeout(60000);
c.setReadTimeout(60000);
c.setDoOutput(true);
c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
c.setRequestProperty("Authorization","Bearer "+idToken);
c.setFixedLengthStreamingMode(bytes.length);
try(OutputStream out=c.getOutputStream()){out.write(bytes);}
int code=c.getResponseCode();
String text=lireFlux(code>=200&&code<300?c.getInputStream():c.getErrorStream());
if(code<200||code>=300)throw new Exception("HTTP "+code+" "+text);
JSONObject r=new JSONObject(text);
if(!r.optBoolean("success",false))throw new Exception(r.optString("error"));
return r;
}finally{c.disconnect();}
}
private String lireFlux(InputStream in)throws Exception{
if(in==null)return "";
try(InputStream i=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
byte[] b=new byte[4096];int n;
while((n=i.read(b))!=-1)out.write(b,0,n);
return new String(out.toByteArray(),StandardCharsets.UTF_8);
}
}
private void initialiserMoteur(String appId,String token){
if(finishing)return;
try{
RtcEngineConfig cfg=new RtcEngineConfig();
cfg.mContext=getApplicationContext();
cfg.mAppId=appId;
cfg.mEventHandler=evenements;
engine=RtcEngine.create(cfg);
engine.setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION);
engine.setClientRole(Constants.CLIENT_ROLE_BROADCASTER);
engine.enableAudio();
engine.setEnableSpeakerphone(speaker);
if(isVideo){
engine.enableVideo();
SurfaceView local=new SurfaceView(this);
local.setZOrderMediaOverlay(true);
localContainer.removeAllViews();
localContainer.addView(local);
engine.setupLocalVideo(new VideoCanvas(local,Constants.RENDER_MODE_HIDDEN,0));
engine.startPreview();
}
engine.joinChannel(token,channel,"",0);
}catch(Exception e){
toast("Erreur audio ou vidéo.");
terminer(true);
}
}
private void envoyerMessageManque(){
if(peerUid==null||myUid==null)return;
String texte="video".equals(type)?"🎥 Appel vidéo manqué":"📞 Appel vocal manqué";
Map<String,Object> m=new HashMap<>();
m.put("sender",myUid);
m.put("receiver",peerUid);
m.put("text",texte);
m.put("type","text");
m.put("timestamp",Timestamp.now());
m.put("delivered",false);
m.put("seen",false);
m.put("deleted",false);
db.collection("private_messages").add(m);
}
private void terminer(boolean majFirestore){
if(finishing)return;
finishing=true;
handler.removeCallbacks(ringTimeout);
arreterChrono();
CallService.arreter(this);
if(listener!=null){listener.remove();listener=null;}
if(majFirestore&&callId!=null){
db.collection("calls").document(callId).update("status","ended","endedAt",Timestamp.now());
}
if(engine!=null){
try{engine.leaveChannel();}catch(Exception ignored){}
RtcEngine.destroy();
engine=null;
}
finish();
}
@Override
public void onBackPressed(){
reduire();
}
@Override
protected void onDestroy(){
CallOverlay.cacher();
actif=null;
handler.removeCallbacks(ringTimeout);
arreterChrono();
CallService.arreter(this);
if(listener!=null){listener.remove();listener=null;}
if(engine!=null){
try{engine.leaveChannel();}catch(Exception ignored){}
RtcEngine.destroy();
engine=null;
}
super.onDestroy();
}
private TextView chronoView;
private String peerPhoto;
private long debutAppel=0L;
private final Runnable chronoTick=new Runnable(){
@Override public void run(){
if(debutAppel>0&&chronoView!=null){
long s=(System.currentTimeMillis()-debutAppel)/1000L;
long h=s/3600L,m=(s%3600L)/60L,sec=s%60L;
if(chronoMini!=null)chronoMini.setText(String.format(java.util.Locale.ROOT,"%02d:%02d",m,sec));
chronoView.setText(isVideo||h>0?String.format(java.util.Locale.ROOT,"%02d:%02d:%02d",h,m,sec):String.format(java.util.Locale.ROOT,"%02d:%02d",m,sec));
handler.postDelayed(this,1000L);
}
}
};
private void demarrerChrono(){
if(debutAppel>0)return;
debutAppel=System.currentTimeMillis();
handler.post(chronoTick);
}
private void arreterChrono(){
debutAppel=0L;
handler.removeCallbacks(chronoTick);
}
private GradientDrawable fond(int c,int rayon){
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(rayon));
g.setColor(c);
return g;
}
private LinearLayout centreVideo;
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
t1.setTypeface(null,android.graphics.Typeface.BOLD);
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
TextView marque=new TextView(this);
marque.setText("");
marque.setTextColor(Color.WHITE);
marque.setTextSize(21);
marque.setTypeface(null,android.graphics.Typeface.BOLD);
entete.addView(marque,new LinearLayout.LayoutParams(-2,-2));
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
nomPill.setTypeface(null,android.graphics.Typeface.BOLD);
colPill.addView(nomPill);
chronoView=new TextView(this);
chronoView.setText("00:00:00");
chronoView.setTextColor(Color.WHITE);
chronoView.setTextSize(15);
colPill.addView(chronoView);
pill.addView(colPill);
FrameLayout.LayoutParams lpP=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
lpP.setMargins(dp(14),dp(84),0,0);
root.addView(pill,lpP);
localContainer=new FrameLayout(this);
GradientDrawable cadreL=new GradientDrawable();
cadreL.setCornerRadius(dp(16));
cadreL.setColor(Color.rgb(20,24,36));
cadreL.setStroke(dp(2),Color.WHITE);
localContainer.setBackground(cadreL);
localContainer.setOutlineProvider(new android.view.ViewOutlineProvider(){
@Override public void getOutline(android.view.View v,android.graphics.Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(16));}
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
TextView lMute=etiquette("Muet");
btnMute=cMute;
cMute.setOnClickListener(v->{
muted=!muted;
if(engine!=null)engine.muteLocalAudioStream(muted);
cMute.setText(muted?"🔇":"🎤");
});
barre.addView(bloc(cMute,lMute));
final TextView cCam=cercle("🎥",Color.rgb(40,40,60));
final TextView lCam=etiquette("Arrêter vidéo");
btnCam=cCam;
cCam.setOnClickListener(v->{
camOff=!camOff;
if(engine!=null)engine.muteLocalVideoStream(camOff);
localContainer.setVisibility(camOff?android.view.View.GONE:android.view.View.VISIBLE);
cCam.setText(camOff?"🚫":"🎥");
lCam.setText(camOff?"Démarrer vidéo":"Arrêter vidéo");
});
barre.addView(bloc(cCam,lCam));
TextView cFlip=cercle("🔄",Color.rgb(40,40,60));
cFlip.setOnClickListener(v->{if(engine!=null)engine.switchCamera();});
barre.addView(bloc(cFlip,etiquette("Caméra inversée")));
TextView cFin=cercle("📞",Color.rgb(220,40,50));
cFin.setOnClickListener(v->terminer(true));
barre.addView(bloc(cFin,etiquette("Raccrocher")));
root.addView(barre,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
construireMiniFenetre(root);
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
l.setTypeface(null,android.graphics.Typeface.BOLD);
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
private void construireUi(){
if(isVideo){construireUiVideo();return;}
FrameLayout root=new FrameLayout(this);
root.setBackgroundColor(Color.rgb(8,10,24));
remoteContainer=new FrameLayout(this);
root.addView(remoteContainer,new FrameLayout.LayoutParams(-1,-1));
LinearLayout col=new LinearLayout(this);
col.setOrientation(LinearLayout.VERTICAL);
col.setGravity(Gravity.CENTER_HORIZONTAL);
TextView marque=new TextView(this);
marque.setText("⬅️");
marque.setTextColor(Color.WHITE);
marque.setTextSize(20);
marque.setTypeface(null,android.graphics.Typeface.BOLD);
marque.setBackgroundColor(Color.rgb(90,0,230));
marque.setPadding(dp(16),dp(14),dp(16),dp(14));
marque.setOnClickListener(v->reduire());
col.addView(marque,new LinearLayout.LayoutParams(-1,-2));
FrameLayout cadre=new FrameLayout(this);
GradientDrawable anneau=new GradientDrawable();
anneau.setShape(GradientDrawable.OVAL);
anneau.setColor(Color.rgb(18,24,40));
anneau.setStroke(dp(3),Color.rgb(124,58,237));
cadre.setBackground(anneau);
ImageView photo=new ImageView(this);
photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
photo.setOutlineProvider(new android.view.ViewOutlineProvider(){
@Override public void getOutline(View v,android.graphics.Outline o){o.setOval(0,0,v.getWidth(),v.getHeight());}
});
photo.setClipToOutline(true);
Bitmap bm=null;
if(peerPhoto!=null&&!peerPhoto.isEmpty()){
try{byte[] b=android.util.Base64.decode(peerPhoto,android.util.Base64.DEFAULT);bm=BitmapFactory.decodeByteArray(b,0,b.length);}catch(Exception ignored){}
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
titre.setTypeface(null,android.graphics.Typeface.BOLD);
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
chronoView.setTypeface(null,android.graphics.Typeface.BOLD);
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
muted=!muted;
if(engine!=null)engine.muteLocalAudioStream(muted);
btnMute.setText(muted?"🔇":"🎤");
});
barre.addView(btnMute);
if(isVideo){
btnCam=bouton("📷",Color.rgb(40,48,70),()->{
camOff=!camOff;
if(engine!=null)engine.muteLocalVideoStream(camOff);
btnCam.setText(camOff?"🚫":"📷");
});
barre.addView(btnCam);
barre.addView(bouton("🔄",Color.rgb(40,48,70),()->{
if(engine!=null)engine.switchCamera();
}));
}
btnSpeaker=bouton("🔊",Color.rgb(40,48,70),()->{
speaker=!speaker;
if(engine!=null)engine.setEnableSpeakerphone(speaker);
btnSpeaker.setText(speaker?"🔊":"🔈");
});
barre.addView(btnSpeaker);
barre.addView(bouton("📞",Color.rgb(230,40,50),()->terminer(true)));
LinearLayout.LayoutParams lpBarre=new LinearLayout.LayoutParams(-1,-2);
lpBarre.topMargin=dp(40);
col.addView(barre,lpBarre);
FrameLayout.LayoutParams lpCol=new FrameLayout.LayoutParams(-1,-1);
root.addView(col,lpCol);
construireMiniFenetre(root);
setContentView(root);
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
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
private boolean enReduction=false;
private FrameLayout miniFenetre;
private void afficherMiniFenetre(){
if(miniFenetre!=null)miniFenetre.setVisibility(View.VISIBLE);
}
private void cacherMiniFenetre(){
if(miniFenetre!=null)miniFenetre.setVisibility(View.GONE);
}
@Override
protected void onResume(){
super.onResume();
actif=this;
if(attentePermission&&CallOverlay.peut(this)){attentePermission=false;toast("Permission accordée. Appuie sur ⬅ pour réduire l'appel.");}
CallOverlay.cacher();
enReduction=false;
cacherMiniFenetre();
}
private void construireMiniFenetre(FrameLayout root){
miniFenetre=new FrameLayout(this);
miniFenetre.setVisibility(View.GONE);
LinearLayout box=new LinearLayout(this);
box.setOrientation(LinearLayout.VERTICAL);
box.setGravity(Gravity.CENTER_HORIZONTAL);
box.setPadding(dp(10),dp(10),dp(10),dp(10));
GradientDrawable fond=new GradientDrawable();
fond.setCornerRadius(dp(14));
fond.setColor(Color.rgb(20,26,44));
fond.setStroke(dp(2),Color.rgb(40,220,110));
box.setBackground(fond);
box.setOnClickListener(v->{
miniFenetre.setVisibility(View.GONE);
enReduction=false;

});
TextView nom=new TextView(this);
nom.setText(peerName);
nom.setTextColor(Color.WHITE);
nom.setTextSize(13);
nom.setTypeface(null,android.graphics.Typeface.BOLD);
box.addView(nom);
chronoMini=new TextView(this);
chronoMini.setText("00:00");
chronoMini.setTextColor(Color.rgb(40,220,110));
chronoMini.setTextSize(12);
box.addView(chronoMini);
LinearLayout boutons=new LinearLayout(this);
boutons.setOrientation(LinearLayout.HORIZONTAL);
boutons.setGravity(Gravity.CENTER);
boutons.setPadding(0,dp(6),0,0);
TextView bMute=new TextView(this);
bMute.setText("🎤");
bMute.setTextSize(16);
bMute.setGravity(Gravity.CENTER);
bMute.setOnClickListener(v->{
muted=!muted;
if(engine!=null)engine.muteLocalAudioStream(muted);
bMute.setText(muted?"🔇":"🎤");
});
boutons.addView(bMute,new LinearLayout.LayoutParams(dp(36),dp(36)));
TextView bFin=new TextView(this);
bFin.setText("📞");
bFin.setTextSize(16);
bFin.setGravity(Gravity.CENTER);
GradientDrawable rouge=new GradientDrawable();
rouge.setShape(GradientDrawable.OVAL);
rouge.setColor(Color.rgb(230,40,50));
bFin.setBackground(rouge);
bFin.setOnClickListener(v->terminer(true));
LinearLayout.LayoutParams lpFin=new LinearLayout.LayoutParams(dp(36),dp(36));
lpFin.setMargins(dp(8),0,0,0);
boutons.addView(bFin,lpFin);
box.addView(boutons);
miniFenetre.addView(box,new FrameLayout.LayoutParams(dp(130),-2));
FrameLayout.LayoutParams lpMini=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);
lpMini.setMargins(0,dp(120),dp(12),0);
root.addView(miniFenetre,lpMini);
}
private TextView chronoMini;
CallOverlay.afficher(this,peerName,debutAppel);
moveTaskToBack(true);
}
private static CallActivity actif;
public static void basculerMuetDepuisOverlay(){
if(actif==null)return;
actif.muted=!actif.muted;
if(actif.engine!=null)actif.engine.muteLocalAudioStream(actif.muted);
}
public static void raccrocherDepuisOverlay(){
if(actif!=null)actif.runOnUiThread(()->actif.terminer(true));
}
private boolean attentePermission=false;
private void reduire(){
if(!CallOverlay.peut(this)){
attentePermission=true;
toast("Autorise l'affichage par-dessus les autres applications, puis reviens ici.");
startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())));
return;
}
attentePermission=false;
enReduction=true;
CallOverlay.afficher(this,peerName,debutAppel);
moveTaskToBack(true);
}
}