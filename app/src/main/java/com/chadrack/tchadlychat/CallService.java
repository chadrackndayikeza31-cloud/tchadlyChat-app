package com.chadrack.tchadlychat;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.SurfaceView;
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
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import io.agora.rtc2.Constants;
import io.agora.rtc2.IRtcEngineEventHandler;
import io.agora.rtc2.RtcEngine;
import io.agora.rtc2.RtcEngineConfig;
import io.agora.rtc2.video.VideoCanvas;
public class CallService extends Service{
public interface Ecouteur{
void surEtat(String texte);
void surConnecte(long debutMs);
void surPret();
void surDistant(int uid);
void surFin(String message);
}
static final String CANAL="appel_en_cours";
static final int NOTIF_ID=4242;
private static final String CALL_TOKEN_URL="https://tchadlychat-server.onrender.com/call-token";
private static final long RING_TIMEOUT=45000L;
private static final Handler UI=new Handler(Looper.getMainLooper());
private static CallService instance;
private static RtcEngine engine;
private static Ecouteur ecouteur;
private static ListenerRegistration listener;
private static FirebaseFirestore db;
private static String callId,channel,type,peerName,peerUid,myUid,role,etatTexte="";
private static String lastStatus="ringing";
private static boolean isVideo,joined,finishing,muted,camOff,moteurPret;
private static boolean speaker=true;
private static long debutAppel=0L;
private static int remoteUid=0;
private static final Runnable ringTimeout=()->{
if(!"ringing".equals(lastStatus)||db==null||callId==null)return;
db.collection("calls").document(callId).update("status","missed","endedAt",Timestamp.now())
.addOnSuccessListener(v->{envoyerMessageManque();terminer(false,"Pas de réponse.");})
.addOnFailureListener(e->terminer(false,"Pas de réponse."));
};
private static final IRtcEngineEventHandler evenements=new IRtcEngineEventHandler(){
@Override public void onJoinChannelSuccess(String ch,int uid,int elapsed){
UI.post(()->setEtat("En attente de l'autre personne..."));
}
@Override public void onUserJoined(int uid,int elapsed){
UI.post(()->{
remoteUid=uid;
setEtat("En communication");
if(debutAppel==0L)debutAppel=System.currentTimeMillis();
if(instance!=null)instance.majNotif("En communication");
if(ecouteur!=null){ecouteur.surConnecte(debutAppel);ecouteur.surDistant(uid);}
});
}
@Override public void onUserOffline(int uid,int reason){
UI.post(()->terminer(true,"Appel terminé."));
}
};
public static void demarrer(Context c,String cid,String ch,String ty,String nom,String pUid,String rl){
FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null)return;
callId=cid;channel=ch;type=ty;
peerName=(nom==null||nom.trim().isEmpty())?"Utilisateur":nom;
peerUid=pUid;role=rl;myUid=u.getUid();
isVideo="video".equals(ty);
db=FirebaseFirestore.getInstance();
joined=false;finishing=false;muted=false;camOff=false;moteurPret=false;
speaker=true;debutAppel=0L;remoteUid=0;lastStatus="ringing";etatTexte="";
Intent i=new Intent(c,CallService.class);
if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);
}
public static boolean enCours(String id){return actif()&&id!=null&&id.equals(callId);}
public static boolean actif(){return instance!=null&&!finishing&&callId!=null;}
public static long debut(){return debutAppel;}
public static String etat(){return etatTexte;}
public static boolean muet(){return muted;}
public static boolean cameraCoupee(){return camOff;}
public static boolean hautParleur(){return speaker;}
public static boolean pret(){return moteurPret;}
public static int uidDistant(){return remoteUid;}
public static void attacher(Ecouteur e){ecouteur=e;}
public static void detacher(Ecouteur e){if(ecouteur==e)ecouteur=null;}
public static void basculerMuet(){
muted=!muted;
if(engine!=null)engine.muteLocalAudioStream(muted);
}
public static void basculerCamera(){
camOff=!camOff;
if(engine!=null)engine.muteLocalVideoStream(camOff);
}
public static void basculerHautParleur(){
speaker=!speaker;
if(engine!=null)engine.setEnableSpeakerphone(speaker);
}
public static void retournerCamera(){
if(engine!=null)engine.switchCamera();
}
public static void previewLocal(SurfaceView v){
if(engine!=null)engine.setupLocalVideo(new VideoCanvas(v,Constants.RENDER_MODE_HIDDEN,0));
}
public static void distant(SurfaceView v,int uid){
if(engine!=null)engine.setupRemoteVideo(new VideoCanvas(v,Constants.RENDER_MODE_HIDDEN,uid));
}
public static Intent intentRetour(Context c){
Intent i=new Intent(c,CallActivity.class);
i.putExtra("callId",callId);
i.putExtra("channel",channel);
i.putExtra("type",type);
i.putExtra("peerName",peerName);
i.putExtra("peerUid",peerUid);
i.putExtra("role",role);
i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
return i;
}
public static void siQuitteApp(Activity a){
if(actif()&&CallOverlay.peut(a))CallOverlay.afficher(a,peerName,debutAppel);
}
public static void terminer(boolean maj,String message){
if(finishing)return;
finishing=true;
UI.removeCallbacks(ringTimeout);
if(listener!=null){listener.remove();listener=null;}
if(maj&&callId!=null&&db!=null){
db.collection("calls").document(callId).update("status","ended","endedAt",Timestamp.now());
}
if(engine!=null){
try{engine.leaveChannel();}catch(Exception ignored){}
RtcEngine.destroy();
engine=null;
}
moteurPret=false;
CallOverlay.cacher();
Ecouteur e=ecouteur;
if(e!=null&&message!=null)e.surFin(message);
if(instance!=null){
instance.stopForeground(true);
instance.stopSelf();
}
}
private static void setEtat(String t){
etatTexte=t;
if(ecouteur!=null)ecouteur.surEtat(t);
}
private static void demarrerEcoute(){
listener=db.collection("calls").document(callId).addSnapshotListener((snap,e)->{
if(e!=null||snap==null||!snap.exists())return;
String st=snap.getString("status");
if(st==null)return;
lastStatus=st;
if("accepted".equals(st)){
if(!joined)rejoindre();
}else if("rejected".equals(st)){
terminer(false,"Appel refusé.");
}else if("ended".equals(st)){
terminer(false,"Appel terminé.");
}else if("missed".equals(st)){
terminer(false,"Pas de réponse.");
}
});
if("callee".equals(role))db.collection("calls").document(callId).update("status","accepted");
if("caller".equals(role))UI.postDelayed(ringTimeout,RING_TIMEOUT);
}
private static void rejoindre(){
joined=true;
setEtat("Connexion...");
new Thread(()->{
try{
final JSONObject r=obtenirToken();
UI.post(()->initMoteur(r.optString("appId"),r.optString("token")));
}catch(Exception e){
UI.post(()->terminer(true,"Connexion impossible."));
}
}).start();
}
private static void initMoteur(String appId,String token){
if(finishing||instance==null)return;
try{
RtcEngineConfig cfg=new RtcEngineConfig();
cfg.mContext=instance.getApplicationContext();
cfg.mAppId=appId;
cfg.mEventHandler=evenements;
engine=RtcEngine.create(cfg);
engine.setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION);
engine.setClientRole(Constants.CLIENT_ROLE_BROADCASTER);
engine.enableAudio();
engine.setEnableSpeakerphone(speaker);
if(isVideo){
engine.enableVideo();
engine.startPreview();
}
engine.joinChannel(token,channel,"",0);
moteurPret=true;
if(ecouteur!=null)ecouteur.surPret();
}catch(Exception e){
terminer(true,"Erreur audio ou vidéo.");
}
}
private static JSONObject obtenirToken()throws Exception{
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
private static String lireFlux(InputStream in)throws Exception{
if(in==null)return "";
try(InputStream i=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
byte[] b=new byte[4096];int n;
while((n=i.read(b))!=-1)out.write(b,0,n);
return new String(out.toByteArray(),StandardCharsets.UTF_8);
}
}
private static void envoyerMessageManque(){
if(peerUid==null||myUid==null||db==null)return;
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
@Override public int onStartCommand(Intent intent,int flags,int startId){
instance=this;
creerCanal();
Notification n=construireNotif("Appel en cours");
if(Build.VERSION.SDK_INT>=29){
int t=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE|(isVideo?ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA:0);
startForeground(NOTIF_ID,n,t);
}else{
startForeground(NOTIF_ID,n);
}
if(listener==null&&!finishing&&callId!=null&&db!=null)demarrerEcoute();
return START_NOT_STICKY;
}
@Override public IBinder onBind(Intent intent){return null;}
@Override public void onDestroy(){
UI.removeCallbacks(ringTimeout);
if(listener!=null){listener.remove();listener=null;}
if(engine!=null){
try{engine.leaveChannel();}catch(Exception ignored){}
RtcEngine.destroy();
engine=null;
}
instance=null;
super.onDestroy();
}
private void creerCanal(){
if(Build.VERSION.SDK_INT>=26){
NotificationChannel c=new NotificationChannel(CANAL,"Appel en cours",NotificationManager.IMPORTANCE_LOW);
NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
if(nm!=null)nm.createNotificationChannel(c);
}
}
private Notification construireNotif(String sous){
PendingIntent pi=PendingIntent.getActivity(this,0,intentRetour(this),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CANAL):new Notification.Builder(this);
return b.setContentTitle("Appel avec "+(peerName==null?"":peerName))
.setContentText(sous)
.setSmallIcon(android.R.drawable.sym_call_outgoing)
.setContentIntent(pi)
.setOngoing(true)
.build();
}
private void majNotif(String sous){
NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
if(nm!=null)nm.notify(NOTIF_ID,construireNotif(sous));
}
public static int volumeAppel=100;
public static void augmenterVolume(){
volumeAppel=volumeAppel>=250?100:volumeAppel+50;
if(engine!=null)engine.adjustPlaybackSignalVolume(volumeAppel);
}
}
