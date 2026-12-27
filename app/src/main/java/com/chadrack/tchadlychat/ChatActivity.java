
package com.chadrack.tchadlychat;import android.Manifest;import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.*;
import com.google.firebase.firestore.*;
import com.google.firebase.messaging.FirebaseMessaging;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
public class ChatActivity extends Activity{
private static final int PICK_MEDIA=1001,PICK_DOC=1003,REQUEST_RECORD_AUDIO=2001,REQUEST_NOTIFICATION_PERMISSION=2002,MAX_RETRIES=8;
private static final long MAX_RECORD_TIME=60000L,MAX_VIDEO_SIZE=50L*1024L*1024L,UPLOAD_RETRY_DELAY=5000L;
private static final String NOTIFICATION_SERVER_URL="https://tchadlychat-server.onrender.com/notify";
private static final String VIDEO_UPLOAD_SERVER_URL="https://tchadlychat-server.onrender.com/create-video-upload";
private static final String SUPABASE_URL="https://ecdzacaaayomyqvtwpyo.supabase.co";
private static final String PREF_QUEUE="tchadly_video_queue",KEY_JOBS="jobs";
private static final ExecutorService UPLOAD_EXECUTOR=Executors.newSingleThreadExecutor();
private static final Handler MAIN=new Handler(Looper.getMainLooper());
private static final List<VideoJob> JOBS=new ArrayList<>();
private static final AtomicBoolean WORKER_BUSY=new AtomicBoolean(false);
private static boolean jobsLoaded=false;
private static WeakReference<ChatActivity> ui;
private static final java.util.Map<String,Bitmap> PHOTO_CACHE=new java.util.HashMap<>();
private final ExecutorService notificationExecutor=Executors.newSingleThreadExecutor();
private final ExecutorService mediaExecutor=Executors.newSingleThreadExecutor();
private final Map<String,DocumentSnapshot> sentDocuments=new HashMap<>(),receivedDocuments=new HashMap<>();
private final LruCache<String,Bitmap> cacheImages=new LruCache<>(30);
private ListenerRegistration sentMessagesListener,receivedMessagesListener;
private TextView tvNomUtilisateur;
private EditText etMessage;
private Button btnEnvoyer;
private ImageButton btnImage;
private LinearLayout layoutMessages;
private ScrollView scrollMessages;
private FirebaseAuth firebaseAuth;
private FirebaseFirestore firestore;
private String senderUid,receiverUid,receiverPseudo,monPseudo,editingMessageId;
private MediaRecorder mediaRecorder;
private MediaPlayer lecteurAudio;
private File lecteurFichier;
private String audioPath;
private boolean isRecording=false,premierPlan=false;
private ImageView imageProfil;
private LinearLayout headerChat;
private String photoReceveur;
private LinearLayout uploadBubble;
private ProgressBar uploadProgressBar;
private TextView uploadProgressText;
private Button btnRetryUpload;
private Button btnPauseUpload;
private TextView uploadTitre;
private final Runnable recordTimeoutRunnable=()->{if(isRecording)arreterEnregistrement();};
private static class VideoJob{
String id,uri,mime,senderUid,receiverUid,path,token,sourcePath,state="QUEUED";
String kind="video",bucket="videos",nom="",parts="";
int partsDone=0;
long size,retryAt;
volatile long sent;
int attempts;
boolean uploaded;
JSONObject toJson()throws Exception{
JSONObject o=new JSONObject();
o.put("id",id);o.put("uri",uri);o.put("mime",mime);o.put("size",size);
o.put("sender",senderUid);o.put("receiver",receiverUid);
o.put("path",path==null?JSONObject.NULL:path);
o.put("token",token==null?JSONObject.NULL:token);
o.put("source",sourcePath==null?JSONObject.NULL:sourcePath);
o.put("state",state);o.put("attempts",attempts);o.put("sent",sent);o.put("uploaded",uploaded);o.put("retryAt",retryAt);
o.put("kind",kind);o.put("bucket",bucket);o.put("nom",nom);o.put("parts",parts);o.put("partsDone",partsDone);
return o;
}
static VideoJob fromJson(JSONObject o){
VideoJob j=new VideoJob();
j.id=o.optString("id");j.uri=o.optString("uri");j.mime=o.optString("mime","video/mp4");
j.size=o.optLong("size");j.senderUid=o.optString("sender");j.receiverUid=o.optString("receiver");
j.path=o.isNull("path")?null:o.optString("path");
j.token=o.isNull("token")?null:o.optString("token");
j.sourcePath=o.isNull("source")?null:o.optString("source");
j.state=o.optString("state","QUEUED");j.attempts=o.optInt("attempts");
j.sent=o.optLong("sent");j.uploaded=o.optBoolean("uploaded",false);j.retryAt=o.optLong("retryAt");
j.kind=o.optString("kind","video");j.bucket=o.optString("bucket","videos");j.nom=o.optString("nom","");
j.parts=o.optString("parts","");j.partsDone=o.optInt("partsDone",0);
return j;
}
}
@Override
protected void onCreate(Bundle savedInstanceState){
super.onCreate(savedInstanceState);
Theme.appliquerFond(this);
setContentView(R.layout.activity_chat);
tvNomUtilisateur=findViewById(R.id.tvNomUtilisateur);
etMessage=findViewById(R.id.etMessage);
btnEnvoyer=findViewById(R.id.btnEnvoyer);
btnImage=findViewById(R.id.btnImage);
layoutMessages=findViewById(R.id.layoutMessages);
scrollMessages=findViewById(R.id.scrollMessages);
if(tvNomUtilisateur==null||etMessage==null||btnEnvoyer==null||btnImage==null||layoutMessages==null||scrollMessages==null){finish();return;}
try{firebaseAuth=FirebaseAuth.getInstance();firestore=FirebaseFirestore.getInstance();}catch(Exception e){finish();return;}
FirebaseUser user=firebaseAuth.getCurrentUser();
if(user==null){finish();return;}
senderUid=user.getUid();
monPseudo=user.getDisplayName();
if(monPseudo==null||monPseudo.trim().isEmpty())monPseudo="Utilisateur";
receiverUid=getIntent().getStringExtra("receiverUid");
messageFavori=getIntent().getStringExtra("messageFavori");
receiverPseudo=getIntent().getStringExtra("receiverPseudo");
if(receiverUid==null||receiverUid.trim().isEmpty()||receiverUid.equals(senderUid)){finish();return;}
if(receiverPseudo==null||receiverPseudo.trim().isEmpty())receiverPseudo="Utilisateur";
ui=new WeakReference<>(this);
tvNomUtilisateur.setText(receiverPseudo);
creerHeaderProfil();
chargerProfilUtilisateur();
ecouterStatutReceveur();
chargerMonPseudo();
enregistrerTokenFCM();
if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQUEST_NOTIFICATION_PERMISSION);
mettreBoutonEnvoyer();
etMessage.addTextChangedListener(new TextWatcher(){
@Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
@Override public void onTextChanged(CharSequence s,int start,int before,int count){if(!isRecording)mettreBoutonEnvoyer();signalerSaisie();verifierMention();}
@Override public void afterTextChanged(Editable s){}
});
ajouterReponsesRapides();
btnEnvoyer.setBackground(getResources().getDrawable(R.drawable.bouton_envoyer_rond));
btnEnvoyer.setTextColor(android.graphics.Color.TRANSPARENT);
btnEnvoyer.setTextSize(1);
btnEnvoyer.setAllCaps(false);
btnEnvoyer.setPadding(0,0,0,0);
btnEnvoyer.setCompoundDrawablesWithIntrinsicBounds(0,0,0,0);
android.graphics.drawable.Drawable fleche=getResources().getDrawable(R.drawable.ic_fleche_envoyer);
btnEnvoyer.setCompoundDrawablesWithIntrinsicBounds(fleche,null,null,null);
btnEnvoyer.setCompoundDrawablePadding(0);
btnEnvoyer.setOnClickListener(v->{if(isRecording){arreterEnregistrement();return;}String t=etMessage.getText().toString().trim();if(t.isEmpty())commencerEnregistrement();else envoyerMessage();});
btnImage.setOnClickListener(v->choisirMedia());
btnEnvoyer.setOnTouchListener((vv,ev)->{if(ev.getAction()==MotionEvent.ACTION_DOWN)vv.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).start();else if(ev.getAction()==MotionEvent.ACTION_UP||ev.getAction()==MotionEvent.ACTION_CANCEL)vv.animate().scaleX(1f).scaleY(1f).setDuration(120).start();return false;});
styliserBarreSaisie();
restaurerBrouillon();
ecouterDemande();
ecouterAmi();
chargerMessages();
ecouterSaisie();
chargerJobs(getApplicationContext());
ajouterBoutonDocument();
traiterFile(getApplicationContext());
}
private boolean activityActive(){return !isFinishing()&&!isDestroyed();}
private void toast(String message){afficherToast(getApplicationContext(),message);}
private static void afficherToast(Context ctx,String message){MAIN.post(()->Toast.makeText(ctx,message,Toast.LENGTH_SHORT).show());}
private String safeString(DocumentSnapshot d,String field){try{Object v=d.get(field);if(v instanceof String)return(String)v;}catch(Exception ignored){}return null;}
private boolean safeBoolean(DocumentSnapshot d,String field){try{Object v=d.get(field);if(v instanceof Boolean)return(Boolean)v;}catch(Exception ignored){}return false;}
private long safeTimestamp(DocumentSnapshot d,String field){try{Object v=d.get(field);if(v instanceof Number)return((Number)v).longValue();if(v instanceof Timestamp)return((Timestamp)v).toDate().getTime();}catch(Exception ignored){}return 0L;}
private int dp(float value){return(int)(value*getResources().getDisplayMetrics().density+0.5f);}
private GradientDrawable formeBulle(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
private String formaterHeure(long timestamp){if(timestamp<=0)return "";return new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(timestamp));}
private LinearLayout creerMessageLayout(boolean mien){
LinearLayout layout=new LinearLayout(this);
layout.setOrientation(LinearLayout.VERTICAL);
layout.setGravity(mien?Gravity.END:Gravity.START);
layout.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT));
return layout;
}
private LinearLayout creerBubble(boolean mien){
LinearLayout bubble=new LinearLayout(this);
bubble.setOrientation(LinearLayout.VERTICAL);
bubble.setPadding(dp(16),dp(10),dp(16),dp(8));
bubble.setBackground(formeBulle(mien?Color.rgb(100,40,230):Color.rgb(40,44,56),20));
LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT);
params.setMargins(dp(12),dp(8),dp(12),dp(4));
bubble.setLayoutParams(params);
return bubble;
}
private void ajouterInfos(LinearLayout bubble,boolean mien,long timestamp,boolean delivered,boolean seen,boolean edited,boolean enAttente){
LinearLayout infoLayout=new LinearLayout(this);
infoLayout.setOrientation(LinearLayout.HORIZONTAL);
infoLayout.setGravity(Gravity.END);
if(edited){
TextView modifie=new TextView(this);
modifie.setText("Modifié ");
modifie.setTextSize(11);
modifie.setTextColor(Color.argb(210,255,255,255));
infoLayout.addView(modifie);
}
TextView heure=new TextView(this);
heure.setText(formaterHeure(timestamp));
heure.setTextSize(11);
heure.setTextColor(Color.argb(210,255,255,255));
infoLayout.addView(heure);
if(mien){
TextView ticks=new TextView(this);
if(enAttente){ticks.setText("  🕒");ticks.setTextColor(Color.WHITE);}else if(seen){ticks.setText("  ✓✓");ticks.setTextColor(Color.rgb(30,150,255));}
else if(delivered){ticks.setText("  ✓✓");ticks.setTextColor(Color.WHITE);}
else{ticks.setText("  ✓");ticks.setTextColor(Color.WHITE);}
ticks.setTextSize(12);
infoLayout.addView(ticks);
}
bubble.addView(infoLayout);
}
private void afficherMessageSupprime(boolean mien,long timestamp){
LinearLayout layout=creerMessageLayout(mien);
LinearLayout bubble=new LinearLayout(this);
bubble.setOrientation(LinearLayout.VERTICAL);
bubble.setPadding(dp(16),dp(10),dp(16),dp(8));
bubble.setBackground(formeBulle(Color.rgb(95,100,110),20));
TextView texte=new TextView(this);
texte.setText("Message supprimé");
texte.setTextSize(15);
texte.setTextColor(Color.LTGRAY);
texte.setTypeface(null,Typeface.ITALIC);
bubble.addView(texte);
TextView heure=new TextView(this);
heure.setText(formaterHeure(timestamp));
heure.setTextSize(11);
heure.setTextColor(Color.LTGRAY);
heure.setGravity(Gravity.END);
bubble.addView(heure);
layout.addView(bubble);
layoutMessages.addView(layout);
}
private static String obtenirIdTokenStatic(){
try{FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();if(u==null)return null;return Tasks.await(u.getIdToken(false),20,TimeUnit.SECONDS).getToken();}catch(Exception e){return null;}
}
private static void ajouterAuthStatic(HttpURLConnection c){String t=obtenirIdTokenStatic();if(t!=null&&!t.isEmpty())c.setRequestProperty("Authorization","Bearer "+t);}
private void enregistrerTokenFCM(){
if(firestore==null||senderUid==null)return;
FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token->{if(token==null||token.trim().isEmpty())return;Map<String,Object> data=new HashMap<>();data.put("fcmToken",token);firestore.collection("users").document(senderUid).set(data,SetOptions.merge());});
}
private void chargerMonPseudo(){
if(firestore==null||senderUid==null)return;
firestore.collection("users").document(senderUid).get().addOnSuccessListener(d->{String n=safeString(d,"pseudo");if(n!=null&&!n.trim().isEmpty())monPseudo=n;});
}

private Bitmap creerAvatar(String nom){
int taille=144;
Bitmap bmp=Bitmap.createBitmap(taille,taille,Bitmap.Config.ARGB_8888);
Canvas c=new Canvas(bmp);
String lettre=(nom==null||nom.trim().isEmpty())?"?":nom.trim().substring(0,1).toUpperCase(Locale.getDefault());
int[] couleurs={Color.rgb(46,180,95),Color.rgb(125,70,180),Color.rgb(30,120,200),Color.rgb(200,110,40),Color.rgb(180,60,90)};
int idx=Math.abs(nom==null?0:nom.hashCode())%couleurs.length;
Paint fond=new Paint(Paint.ANTI_ALIAS_FLAG);
fond.setColor(couleurs[idx]);
c.drawCircle(taille/2f,taille/2f,taille/2f,fond);
Paint texte=new Paint(Paint.ANTI_ALIAS_FLAG);
texte.setColor(Color.WHITE);
texte.setTextSize(taille*0.5f);
texte.setTextAlign(Paint.Align.CENTER);
texte.setTypeface(Typeface.DEFAULT_BOLD);
Paint.FontMetrics fm=texte.getFontMetrics();
float y=taille/2f-(fm.ascent+fm.descent)/2f;
c.drawText(lettre,taille/2f,y,texte);
return bmp;
}
private void creerHeaderProfil(){
if(tvNomUtilisateur==null)return;
ViewParent p=tvNomUtilisateur.getParent();
if(!(p instanceof LinearLayout))return;
LinearLayout parent=(LinearLayout)p;
int index=parent.indexOfChild(tvNomUtilisateur);
parent.removeView(tvNomUtilisateur);
headerChat=new LinearLayout(this);
headerChat.setOrientation(LinearLayout.HORIZONTAL);
headerChat.setGravity(Gravity.CENTER_VERTICAL);
headerChat.setPadding(dp(12),dp(8),dp(12),dp(8));
imageProfil=new ImageView(this);
imageProfil.setScaleType(ImageView.ScaleType.CENTER_CROP);
LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(48),dp(48));
ip.setMargins(0,0,dp(12),0);
imageProfil.setLayoutParams(ip);
imageProfil.setBackground(formeBulle(Color.LTGRAY,50));
imageProfil.setClipToOutline(true);
imageProfil.setOnClickListener(v->{ouvrirProfil();});
imageProfil.setImageBitmap(PHOTO_CACHE.containsKey(receiverUid)?PHOTO_CACHE.get(receiverUid):creerAvatar(receiverPseudo));
tvNomUtilisateur.setTextSize(18);
tvNomUtilisateur.setTextColor(Color.YELLOW);
tvNomUtilisateur.setTypeface(null,Typeface.BOLD);
headerChat.addView(imageProfil);
tvNomUtilisateur.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT));
LinearLayout colNom=new LinearLayout(this);
colNom.setOrientation(LinearLayout.VERTICAL);
colNom.addView(tvNomUtilisateur);
tvStatutHeader=new TextView(this);
tvStatutHeader.setTextSize(12);
tvStatutHeader.setText("Hors ligne");
tvStatutHeader.setTextColor(Color.rgb(150,165,185));
colNom.addView(tvStatutHeader);
headerChat.addView(colNom,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f));
tvNomUtilisateur.setOnClickListener(v->ouvrirProfil());
headerChat.addView(creerBoutonAppel("📞","audio"));
headerChat.addView(creerBoutonAppel("🎥","video"));
headerChat.addView(creerBoutonRecherche());
headerChat.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
headerChat.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{Color.rgb(20,28,40),Color.rgb(40,22,70)}));
if(index>=0&&index<=parent.getChildCount())parent.addView(headerChat,index);else parent.addView(headerChat,0);
}
private TextView creerBoutonAppel(String texte,String type){
TextView b=new TextView(this);
b.setText(texte);
b.setTextSize(20);
b.setTextColor(Color.WHITE);
b.setGravity(Gravity.CENTER);
b.setBackground(formeBulle(Color.rgb(46,180,95),50));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(44),dp(44));
p.setMargins(dp(6),0,0,0);
b.setLayoutParams(p);
b.setOnClickListener(v->demarrerAppel(type));
return b;
}
private TextView tvStatutHeader;
private ListenerRegistration statutListener;
private DocumentSnapshot dernierDocReceveur;
private final Runnable rafraichirStatutRunnable=new Runnable(){
@Override
public void run(){
majStatutHeader();
MAIN.postDelayed(this,30000L);
}
};
private void majStatutHeader(){
if(tvStatutHeader==null||dernierDocReceveur==null)return;
tvStatutHeader.setText(Statut.texte(dernierDocReceveur));
tvStatutHeader.setTextColor(Statut.enLigne(dernierDocReceveur)?Color.rgb(40,220,125):Color.rgb(150,165,185));
if(imageProfil!=null){boolean on=Statut.enLigne(dernierDocReceveur);imageProfil.setPadding(dp(3),dp(3),dp(3),dp(3));GradientDrawable g=new GradientDrawable();g.setShape(GradientDrawable.OVAL);g.setColor(Color.TRANSPARENT);g.setStroke(dp(3),on?Color.rgb(40,220,125):Color.rgb(90,100,115));imageProfil.setBackground(g);}
}
private void ecouterStatutReceveur(){
if(firestore==null||receiverUid==null)return;
if(statutListener!=null)statutListener.remove();
statutListener=firestore.collection("users").document(receiverUid).addSnapshotListener((d,e)->{
if(e!=null||d==null||!d.exists())return;
dernierDocReceveur=d;
majStatutHeader();
});
MAIN.removeCallbacks(rafraichirStatutRunnable);
MAIN.postDelayed(rafraichirStatutRunnable,30000L);
}
private void chargerProfilUtilisateur(){
if(receiverUid==null||firestore==null)return;
firestore.collection("users").document(receiverUid).get().addOnSuccessListener(d->{
if(!activityActive()||!d.exists())return;
String nom=safeString(d,"pseudo");
if(nom==null||nom.trim().isEmpty())nom=safeString(d,"name");
if(nom==null||nom.trim().isEmpty())nom=safeString(d,"username");
if(nom==null||nom.trim().isEmpty())nom=receiverPseudo;
receiverPseudo=nom;
tvNomUtilisateur.setText(nom);
if(imageProfil!=null&&!PHOTO_CACHE.containsKey(receiverUid))imageProfil.setImageBitmap(creerAvatar(nom));
String base64Photo=safeString(d,"photoBase64");
photoReceveur=base64Photo;
if(base64Photo!=null&&!base64Photo.trim().isEmpty()){chargerImageProfilBase64(base64Photo);return;}
String photo=safeString(d,"photoUrl");
if(photo==null||photo.trim().isEmpty())photo=safeString(d,"photoURL");
if(photo==null||photo.trim().isEmpty())photo=safeString(d,"profileImage");
if(photo==null||photo.trim().isEmpty())photo=safeString(d,"imageUrl");
if(photo!=null&&!photo.trim().isEmpty())chargerImageProfil(photo);
});
}

private void chargerImageProfilBase64(String encoded){
new Thread(()->{
Bitmap b=decoderBase64(encoded,256);
if(b!=null){PHOTO_CACHE.put(receiverUid,b);}if(b!=null){PHOTO_CACHE.put(receiverUid,b);}if(b!=null){PHOTO_CACHE.put(receiverUid,b);}if(b!=null)runOnUiThread(()->{if(activityActive()&&imageProfil!=null)imageProfil.setImageBitmap(b);else b.recycle();});
}).start();
}
private void chargerImageProfil(String link){
new Thread(()->{
HttpURLConnection c=null;
try{
c=(HttpURLConnection)new URL(link).openConnection();
c.setConnectTimeout(10000);c.setReadTimeout(10000);
if(c.getResponseCode()<200||c.getResponseCode()>=300)return;
BitmapFactory.Options o=new BitmapFactory.Options();o.inPreferredConfig=Bitmap.Config.RGB_565;
Bitmap b;
try(InputStream in=c.getInputStream()){b=BitmapFactory.decodeStream(in,null,o);}
if(b!=null){PHOTO_CACHE.put(receiverUid,b);}if(b!=null){PHOTO_CACHE.put(receiverUid,b);}if(b!=null){PHOTO_CACHE.put(receiverUid,b);}if(b!=null)runOnUiThread(()->{if(activityActive()&&imageProfil!=null)imageProfil.setImageBitmap(b);else b.recycle();});
}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
}).start();
}
private Bitmap decoderBase64(String encoded,int max){
try{
byte[] bytes=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
BitmapFactory.Options o=new BitmapFactory.Options();
o.inJustDecodeBounds=true;
BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
int s=1;
while(o.outWidth/s>max||o.outHeight/s>max)s*=2;
o.inJustDecodeBounds=false;o.inSampleSize=s;o.inPreferredConfig=Bitmap.Config.RGB_565;
return BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
}catch(Exception|OutOfMemoryError e){return null;}
}
private Bitmap obtenirMiniature(String id,String encoded){
Bitmap b=cacheImages.get(id);
if(b!=null)return b;
b=decoderBase64(encoded,600);
if(b!=null)cacheImages.put(id,b);
return b;
}
private void mettreBoutonEnvoyer(){
if(btnEnvoyer==null||etMessage==null)return;
if(isRecording){appliquerIcone(R.drawable.ic_stop_envoyer);btnEnvoyer.setContentDescription("Arrêter l'enregistrement");}
else if(etMessage.getText().toString().trim().isEmpty()){appliquerIcone(R.drawable.ic_micro_envoyer);btnEnvoyer.setContentDescription("Enregistrer un message vocal");}
else{appliquerIcone(R.drawable.ic_fleche_envoyer);btnEnvoyer.setContentDescription("Envoyer le message");}
}
private void envoyerMessage(){creerDemandeSiBesoin();
if(firestore==null||senderUid==null||receiverUid==null)return;
String texte=etMessage.getText().toString().trim();
if(texte.isEmpty())return;
if(editingMessageId!=null){
String id=editingMessageId;
firestore.collection("private_messages").document(id).update("text",texte,"edited",true,"editedAt",Timestamp.now()).addOnSuccessListener(v->{if(!activityActive())return;editingMessageId=null;etMessage.setText("");mettreBoutonEnvoyer();}).addOnFailureListener(e->toast("Modification échouée."));
return;
}
Map<String,Object> m=new HashMap<>();
m.put("sender",senderUid);m.put("receiver",receiverUid);m.put("text",texte);ajouterReponse(m);m.put("type","text");m.put("timestamp",Timestamp.now());m.put("delivered",false);m.put("seen",false);m.put("deleted",false);
firestore.collection("private_messages").add(m).addOnSuccessListener(ref->{if(activityActive())etMessage.setText("");envoyerNotification(ref.getId());masquerSysteme();masquerSysteme();}).addOnFailureListener(e->toast("Envoi impossible (connexion ou utilisateur bloqué)."));
}
private void envoyerNotification(String messageId){
notifierMentions(messageId,etMessage==null?"":etMessage.getText().toString());
if(messageId==null||messageId.trim().isEmpty())return;
try{new Thread(()->notifierServeur(messageId)).start();}catch(Exception ignored){}
}
private void demarrerAppel(String type){
if(!permissionsAppelOk())return;
if(firestore==null||senderUid==null||receiverUid==null)return;
final String channel="call_"+UUID.randomUUID().toString().replace("-","");
Map<String,Object> appel=new HashMap<>();
appel.put("caller",senderUid);
appel.put("callee",receiverUid);
appel.put("type",type);
appel.put("status","ringing");
appel.put("channel",channel);
appel.put("createdAt",Timestamp.now());
firestore.collection("calls").add(appel).addOnSuccessListener(ref->{
new Thread(()->notifierAppel(ref.getId())).start();
if(!activityActive())return;
if(!activityActive())return;
Intent i=new Intent(ChatActivity.this,CallActivity.class);
i.putExtra("callId",ref.getId());
i.putExtra("channel",channel);
i.putExtra("type",type);
i.putExtra("peerName",receiverPseudo);
i.putExtra("peerPhoto",photoReceveur==null?"":photoReceveur);
i.putExtra("role","caller");
i.putExtra("peerUid",receiverUid);
startActivity(i);
}).addOnFailureListener(e->toast("Appel impossible. Vérifiez la connexion."));
}
/*private void demarrerAppel(String type){
if(!permissionsAppelOk())return;
if(firestore==null||senderUid==null||receiverUid==null)return;
Map<String,Object> appel=new HashMap<>();
appel.put("caller",senderUid);
appel.put("callee",receiverUid);
appel.put("type",type);
appel.put("status","ringing");
appel.put("channel","call_"+UUID.randomUUID().toString().replace("-",""));
appel.put("createdAt",Timestamp.now());
firestore.collection("calls").add(appel)
.addOnSuccessListener(ref->toast("Appel en cours..."))
.addOnFailureListener(e->toast("Appel impossible. Vérifiez la connexion."));
}*/
private static void notifierServeur(String messageId){
HttpURLConnection c=null;
try{
c=(HttpURLConnection)new URL(NOTIFICATION_SERVER_URL).openConnection();
c.setRequestMethod("POST");c.setConnectTimeout(60000);c.setReadTimeout(60000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
ajouterAuthStatic(c);
JSONObject j=new JSONObject();j.put("messageId",messageId);
byte[] b=j.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);
try(OutputStream out=c.getOutputStream()){out.write(b);}
c.getResponseCode();
}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
}
private LinearLayout barreRec;
private TextView tvChrono,btnRecSupprimer,btnRecPause;
private boolean enPause=false;
private long debutRec=0,cumulRec=0;
private final Runnable chronoRunnable=new Runnable(){
@Override
public void run(){
if(!isRecording)return;
long t=cumulRec+(enPause?0:System.currentTimeMillis()-debutRec);
if(tvChrono!=null)tvChrono.setText("● "+formatTemps(t));
MAIN.postDelayed(this,500L);
}
};
private String formatTemps(long ms){long s=ms/1000;return String.format(Locale.FRANCE,"%02d:%02d",s/60,s%60);}
private Handler uploadHandler(){return MAIN;}
private void afficherBarreRec(){
if(barreRec!=null)return;
LinearLayout parent=(LinearLayout)etMessage.getParent();
int idx=parent.indexOfChild(etMessage);
etMessage.setVisibility(View.GONE);
btnImage.setVisibility(View.GONE);
barreRec=new LinearLayout(this);
barreRec.setOrientation(LinearLayout.HORIZONTAL);
barreRec.setGravity(Gravity.CENTER_VERTICAL);
barreRec.setLayoutParams(new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f));
btnRecSupprimer=new TextView(this);
btnRecSupprimer.setText("🗑");
btnRecSupprimer.setTextSize(24);
btnRecSupprimer.setPadding(dp(12),dp(8),dp(12),dp(8));
btnRecSupprimer.setOnClickListener(v->supprimerEnregistrement());
tvChrono=new TextView(this);
tvChrono.setText("● 00:00");
tvChrono.setTextColor(Color.rgb(255,80,80));
tvChrono.setTextSize(16);
btnRecPause=new TextView(this);
btnRecPause.setText("⏸");
btnRecPause.setTextSize(24);
btnRecPause.setPadding(dp(12),dp(8),dp(12),dp(8));
btnRecPause.setOnClickListener(v->basculerPause());
barreRec.addView(btnRecSupprimer);
barreRec.addView(tvChrono,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f));
barreRec.addView(btnRecPause);
parent.addView(barreRec,idx);
}
private void masquerBarreRec(){
MAIN.removeCallbacks(chronoRunnable);
if(barreRec!=null&&barreRec.getParent()!=null)((ViewGroup)barreRec.getParent()).removeView(barreRec);
barreRec=null;tvChrono=null;btnRecSupprimer=null;btnRecPause=null;
etMessage.setVisibility(View.VISIBLE);
btnImage.setVisibility(View.VISIBLE);
}
private void basculerPause(){
if(mediaRecorder==null||!isRecording)return;
try{
if(enPause){
mediaRecorder.resume();
debutRec=System.currentTimeMillis();
enPause=false;
btnRecPause.setText("⏸");
}else{
mediaRecorder.pause();
cumulRec+=System.currentTimeMillis()-debutRec;
enPause=true;
btnRecPause.setText("▶");
}
}catch(Exception e){toast("Pause impossible.");}
}
private void supprimerEnregistrement(){
isRecording=false;
uploadHandler().removeCallbacks(recordTimeoutRunnable);
try{if(mediaRecorder!=null)mediaRecorder.stop();}catch(Exception ignored){}
libererMediaRecorder();
if(audioPath!=null)try{new File(audioPath).delete();}catch(Exception ignored){}
masquerBarreRec();
mettreBoutonEnvoyer();
toast("Enregistrement supprimé.");
}
private void commencerEnregistrement(){
if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},REQUEST_RECORD_AUDIO);return;}
try{
File f=new File(getCacheDir(),"audio_"+System.currentTimeMillis()+".m4a");
audioPath=f.getAbsolutePath();
mediaRecorder=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
mediaRecorder.setAudioEncodingBitRate(64000);
mediaRecorder.setAudioSamplingRate(44100);
mediaRecorder.setOutputFile(audioPath);
mediaRecorder.prepare();
mediaRecorder.start();
isRecording=true;
enPause=false;
cumulRec=0;
debutRec=System.currentTimeMillis();
mettreBoutonEnvoyer();
afficherBarreRec();
MAIN.post(chronoRunnable);
uploadHandler().removeCallbacks(recordTimeoutRunnable);
uploadHandler().postDelayed(recordTimeoutRunnable,MAX_RECORD_TIME);
}catch(Exception e){isRecording=false;libererMediaRecorder();toast("Impossible de démarrer l'enregistrement.");}
}
private void arreterEnregistrement(){
if(!isRecording)return;
isRecording=false;
uploadHandler().removeCallbacks(recordTimeoutRunnable);
boolean ok=true;
try{
if(enPause&&mediaRecorder!=null)mediaRecorder.resume();
if(mediaRecorder!=null)mediaRecorder.stop();
}catch(Exception e){ok=false;}
libererMediaRecorder();
masquerBarreRec();
mettreBoutonEnvoyer();
if(audioPath==null)return;
File f=new File(audioPath);
if(!ok||!f.exists()||f.length()<100){f.delete();toast("Enregistrement trop court.");return;}
envoyerAudio(f);
}
private void annulerEnregistrement(){
isRecording=false;
uploadHandler().removeCallbacks(recordTimeoutRunnable);
MAIN.removeCallbacks(chronoRunnable);
try{if(mediaRecorder!=null)mediaRecorder.stop();}catch(Exception ignored){}
libererMediaRecorder();
if(audioPath!=null)try{new File(audioPath).delete();}catch(Exception ignored){}
}
private void libererMediaRecorder(){
try{if(mediaRecorder!=null)mediaRecorder.reset();}catch(Exception ignored){}
try{if(mediaRecorder!=null)mediaRecorder.release();}catch(Exception ignored){}
mediaRecorder=null;
}
private void exporterEtAfficher(String url){
String nom=url.substring(url.lastIndexOf('/')+1);
String chemin=ExportVideo.exporter(getApplicationContext(),url,nom);
MAIN.post(()->{
toast(chemin==null?"Enregistrement impossible.":"Vidéo enregistrée : "+chemin);
if(activityActive())afficherMessagesCombines();
});
}
private void telechargerVideo(String url){
toast("Téléchargement en cours...");
if(VideoCache.existe(getApplicationContext(),url)){mediaExecutor.execute(()->exporterEtAfficher(url));return;}
VideoCache.telecharger(getApplicationContext(),url,new VideoCache.Callback(){
@Override
public void onFini(java.io.File f){exporterEtAfficher(url);}
@Override
public void onErreur(String msg){MAIN.post(()->toast("Téléchargement échoué."));}
});
}
private static void notifierAppel(String callId){
HttpURLConnection c=null;
try{
c=(HttpURLConnection)new URL("https://tchadlychat-server.onrender.com/notify-call").openConnection();
c.setRequestMethod("POST");c.setConnectTimeout(60000);c.setReadTimeout(60000);c.setDoOutput(true);
c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
ajouterAuthStatic(c);
JSONObject j=new JSONObject();j.put("callId",callId);
byte[] b=j.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);
try(OutputStream out=c.getOutputStream()){out.write(b);}
c.getResponseCode();
}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
}
private void envoyerAudio(File audio){
if(firestore==null||senderUid==null||receiverUid==null||audio==null||!audio.exists())return;
try{mediaExecutor.execute(()->{
try{
byte[] bytes;
try(InputStream in=new FileInputStream(audio);ByteArrayOutputStream out=new ByteArrayOutputStream()){
byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);bytes=out.toByteArray();
}
String encoded=android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP);
long dureeMs=0;try{MediaMetadataRetriever mr=new MediaMetadataRetriever();mr.setDataSource(audio.getAbsolutePath());String dd=mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);mr.release();if(dd!=null)dureeMs=Long.parseLong(dd);}catch(Exception ignored){}
if(encoded.length()>900000){toast("Message vocal trop long.");return;}
Map<String,Object> m=new HashMap<>();
m.put("sender",senderUid);m.put("receiver",receiverUid);m.put("type","audio");m.put("audioBase64",encoded);m.put("audioDuree",dureeMs);m.put("text","Message vocal");m.put("timestamp",Timestamp.now());m.put("delivered",false);m.put("seen",false);m.put("deleted",false);
runOnUiThread(()->firestore.collection("private_messages").add(m).addOnSuccessListener(r->envoyerNotification(r.getId())).addOnFailureListener(e->toast("Échec de l'envoi audio.")));
}catch(Exception e){toast("Impossible de lire l'audio.");}finally{audio.delete();}
});}catch(Exception e){toast("Service d'envoi indisponible.");}
}
/*@Override
public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){
super.onRequestPermissionsResult(requestCode,permissions,results);
if(requestCode==REQUEST_RECORD_AUDIO){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)commencerEnregistrement();else toast("Autorisation du microphone refusée.");}
}*/
@Override
public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
super.onRequestPermissionsResult(requestCode,permissions,grantResults);
if(requestCode==REQUEST_RECORD_AUDIO){
if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)commencerEnregistrement();
else toast("Autorisation du microphone refusée.");
}
if(requestCode==3001){
boolean ok=true;
for(int r:grantResults)if(r!=PackageManager.PERMISSION_GRANTED)ok=false;
if(!ok)toast("Autorisé le micro et lecaméra pour appeler.");
}
}
private void choisirMedia(){
Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
i.addCategory(Intent.CATEGORY_OPENABLE);
i.setType("*/*");
i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"});
i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
try{startActivityForResult(i,PICK_MEDIA);}catch(Exception e){toast("Impossible d'ouvrir les fichiers.");}
}
@Override
protected void onActivityResult(int requestCode,int resultCode,Intent data){
super.onActivityResult(requestCode,resultCode,data);
if(requestCode==PICK_DOC&&resultCode==RESULT_OK&&data!=null&&data.getData()!=null){envoyerDocument(data.getData());return;}
if(requestCode!=PICK_MEDIA||resultCode!=RESULT_OK||data==null||data.getData()==null)return;
Uri uri=data.getData();
try{int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);getContentResolver().takePersistableUriPermission(uri,flags);}catch(Exception ignored){}
String mime=getContentResolver().getType(uri);
if(mime==null)mime="";
if(mime.startsWith("video/"))envoyerVideo(uri,mime);
else if(mime.startsWith("image/"))envoyerImage(uri,mime);
else toast("Choisissez une image ou une vidéo.");
}
private long obtenirTailleUri(Uri uri){
if(uri==null)return-1;
try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.SIZE},null,null,null)){
if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.SIZE);if(i>=0&&!c.isNull(i))return c.getLong(i);}
}catch(Exception ignored){}
try(InputStream in=getContentResolver().openInputStream(uri)){
if(in==null)return-1;
long size=0;byte[] b=new byte[32768];int n;
while((n=in.read(b))!=-1){size+=n;if(size>MAX_VIDEO_SIZE)return size;}
return size;
}catch(Exception e){return-1;}
}
private void envoyerVideo(Uri uri,String mime){
if(uri==null||firestore==null||senderUid==null||receiverUid==null)return;
long size=obtenirTailleUri(uri);
if(size<=0){toast("Impossible de lire la taille de la vidéo.");return;}
if(size>MAX_VIDEO_SIZE){toast("La vidéo dépasse la limite de 50 Mo.");return;}
VideoJob job=new VideoJob();
job.id=firestore.collection("private_messages").document().getId();
job.uri=uri.toString();
job.mime=mime==null||mime.isEmpty()?"video/mp4":mime;
job.size=size;
job.senderUid=senderUid;
job.receiverUid=receiverUid;
job.state="QUEUED";
synchronized(JOBS){JOBS.add(job);}
sauvegarderJobs(getApplicationContext());
toast("Vidéo ajoutée à l'envoi.");
rafraichirBulleUpload();
traiterFile(getApplicationContext());
}
private static void chargerJobs(Context ctx){
if(jobsLoaded)return;
jobsLoaded=true;
try{
String s=ctx.getSharedPreferences(PREF_QUEUE,Context.MODE_PRIVATE).getString(KEY_JOBS,"[]");
JSONArray a=new JSONArray(s);
synchronized(JOBS){
JOBS.clear();
for(int i=0;i<a.length();i++){
VideoJob j=VideoJob.fromJson(a.getJSONObject(i));
if("UPLOADING".equals(j.state)||"SAVING".equals(j.state))j.state="QUEUED";
JOBS.add(j);
}
}
}catch(Exception ignored){}
}
private static void sauvegarderJobs(Context ctx){
try{
    JSONArray a=new JSONArray();
synchronized(JOBS){for(VideoJob j:JOBS)a.put(j.toJson());}
ctx.getSharedPreferences(PREF_QUEUE,Context.MODE_PRIVATE).edit().putString(KEY_JOBS,a.toString()).apply();
}catch(Exception ignored){}
}
private static VideoJob prochainJob(){
long now=System.currentTimeMillis();
synchronized(JOBS){
for(VideoJob j:JOBS)if("QUEUED".equals(j.state)&&j.retryAt<=now)return j;
}
return null;
}
private static long delaiProchain(){
long now=System.currentTimeMillis();
long best=-1;
synchronized(JOBS){
for(VideoJob j:JOBS)if("QUEUED".equals(j.state)&&j.retryAt>now){long d=j.retryAt-now;if(best<0||d<best)best=d;}
}
return best;
}
private static void traiterFile(Context ctx){
if(WORKER_BUSY.get())return;
VideoJob job=prochainJob();
if(job==null){
long d=delaiProchain();
if(d>0)MAIN.postDelayed(()->traiterFile(ctx),d);
return;
}
if(!WORKER_BUSY.compareAndSet(false,true))return;
job.state="UPLOADING";
sauvegarderJobs(ctx);
notifierUi();
UPLOAD_EXECUTOR.execute(()->{
try{executerJob(ctx,job);}
finally{WORKER_BUSY.set(false);MAIN.post(()->traiterFile(ctx));}
});
}
private static void executerJob(Context ctx,VideoJob job){
if("document".equals(job.kind)){executerDocDrive(ctx,job);return;}
try{
if(job.sourcePath==null){job.sourcePath=copierSource(ctx,job);sauvegarderJobs(ctx);}
if(!job.uploaded){
if(job.path==null||job.token==null){creerSession(job);sauvegarderJobs(ctx);}
uploadFichier(job);
job.uploaded=true;
sauvegarderJobs(ctx);
}
job.state="SAVING";
sauvegarderJobs(ctx);
notifierUi();
enregistrerMessageVideo(job);
notifierServeur(job.id);if("video".equals(job.kind))VideoCache.copierLocal(ctx,SUPABASE_URL+"/storage/v1/object/public/videos/"+job.path,new File(job.sourcePath));
File f=new File(job.sourcePath);
if(f.exists())f.delete();
synchronized(JOBS){JOBS.remove(job);}
sauvegarderJobs(ctx);
notifierUi();
afficherToast(ctx,"Vidéo envoyée.");
}catch(Exception e){
android.util.Log.e("VIDEO_UPLOAD","Echec envoi video: "+e.getMessage(),e);
if("PAUSED".equals(job.state)){sauvegarderJobs(ctx);notifierUi();return;}
job.attempts++;
if(!job.uploaded){job.path=null;job.token=null;}
if(job.attempts>=MAX_RETRIES){job.state="FAILED";}
else{job.state="QUEUED";job.retryAt=System.currentTimeMillis()+UPLOAD_RETRY_DELAY*Math.min(job.attempts,6);}
sauvegarderJobs(ctx);
notifierUi();
}
}
private static String copierSource(Context ctx,VideoJob job)throws IOException{
File target=new File(ctx.getCacheDir(),"upload_"+job.id+".tmp");
try(InputStream in=ctx.getContentResolver().openInputStream(Uri.parse(job.uri));OutputStream out=new FileOutputStream(target)){
if(in==null)throw new IOException("Source inaccessible");
byte[] b=new byte[65536];long total=0;int n;
while((n=in.read(b))!=-1){out.write(b,0,n);total+=n;}
out.flush();
if(total!=job.size)throw new IOException("Taille du fichier modifiée");
}
return target.getAbsolutePath();
}
private static String lireFlux(InputStream in)throws IOException{
if(in==null)return "";
try(InputStream i=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
byte[] b=new byte[4096];int n;
while((n=i.read(b))!=-1)out.write(b,0,n);
return new String(out.toByteArray(),StandardCharsets.UTF_8);
}
}
private boolean permissionsAppelOk(){
String[] besoins={Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA};
List<String> manquantes=new ArrayList<>();
for(String p:besoins){
if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)manquantes.add(p);
}
if(manquantes.isEmpty())return true;
requestPermissions(manquantes.toArray(new String[0]),3001);
return false;
}
/*@Override
public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
super.onRequestPermissionsResult(requestCode,permissions,grantResults);
if(requestCode==3001){
boolean ok=true;
for(int r:grantResults)if(r!=PackageManager.PERMISSION_GRANTED)ok=false;
if(!ok)toast("Ukeneye uburenganzira bwa micro na caméra kugira ngo uhamagare.");
}
}*/
private static void creerSession(VideoJob job)throws Exception{
HttpURLConnection c=(HttpURLConnection)new URL(VIDEO_UPLOAD_SERVER_URL).openConnection();
try{
c.setRequestMethod("POST");c.setConnectTimeout(30000);c.setReadTimeout(60000);c.setDoOutput(true);
c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
ajouterAuthStatic(c);
JSONObject body=new JSONObject();
body.put("userId",job.senderUid);body.put("receiverUid",job.receiverUid);body.put("fileSize",job.size);body.put("mimeType",job.mime);body.put("fileName",new File(job.sourcePath).getName());body.put("bucket",job.bucket);body.put("ext",extOf(job));
byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
c.setFixedLengthStreamingMode(bytes.length);
try(OutputStream out=c.getOutputStream()){out.write(bytes);}
int code=c.getResponseCode();
String text=lireFlux(code>=200&&code<300?c.getInputStream():c.getErrorStream());
if(code<200||code>=300)throw new IOException("Session HTTP "+code+" "+text);
JSONObject s=new JSONObject(text);
if(!s.optBoolean("success",false))throw new IOException("Session refusée: "+s.optString("error"));
job.path=s.getString("path");
job.token=s.getString("token");
}finally{c.disconnect();}
}
private static JSONObject postJsonAuth(String url,JSONObject body)throws Exception{
HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
try{
c.setRequestMethod("POST");c.setConnectTimeout(60000);c.setReadTimeout(60000);c.setDoOutput(true);
c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
ajouterAuthStatic(c);
byte[] b=body.toString().getBytes(StandardCharsets.UTF_8);
c.setFixedLengthStreamingMode(b.length);
try(OutputStream out=c.getOutputStream()){out.write(b);}
int code=c.getResponseCode();
String t=lireFlux(code>=200&&code<300?c.getInputStream():c.getErrorStream());
if(code<200||code>=300)throw new IOException("HTTP "+code+" "+t);
JSONObject r=new JSONObject(t);
if(!r.optBoolean("success",false))throw new IOException(r.optString("error"));
return r;
}finally{c.disconnect();}
}
private static String envoyerDriveResumable(VideoJob job)throws Exception{
File f=new File(job.sourcePath);
long debut=0;
HttpURLConnection s=(HttpURLConnection)new URL(job.path).openConnection();
try{
s.setRequestMethod("PUT");s.setConnectTimeout(30000);s.setReadTimeout(60000);
s.setRequestProperty("Content-Range","bytes */"+job.size);
int code=s.getResponseCode();
if(code==200||code==201)return new JSONObject(lireFlux(s.getInputStream())).getString("id");
String range=s.getHeaderField("Range");
if(range!=null)debut=Long.parseLong(range.substring(range.lastIndexOf('-')+1))+1;
}finally{s.disconnect();}
if(debut>=job.size)throw new IOException("Upload Drive incomplet");
HttpURLConnection p=(HttpURLConnection)new URL(job.path).openConnection();
try{
p.setRequestMethod("PUT");p.setConnectTimeout(30000);p.setReadTimeout(600000);p.setDoOutput(true);p.setUseCaches(false);
p.setFixedLengthStreamingMode(job.size-debut);
p.setRequestProperty("Content-Type",job.mime);
p.setRequestProperty("Content-Range","bytes "+debut+"-"+(job.size-1)+"/"+job.size);
try(InputStream in=new FileInputStream(f);OutputStream out=p.getOutputStream()){
long saute=0;
while(saute<debut){long k=in.skip(debut-saute);if(k<=0)throw new IOException("Saut impossible");saute+=k;}
byte[] b=new byte[65536];
int n;
long sent=debut,derniere=debut;
while((n=in.read(b))!=-1){
out.write(b,0,n);sent+=n;
if("PAUSED".equals(job.state))throw new IOException("PAUSE");
if(sent-derniere>=262144||sent==job.size){derniere=sent;job.sent=sent;notifierUi();}
}
out.flush();
}
int code=p.getResponseCode();
String rep=lireFlux(code>=200&&code<300?p.getInputStream():p.getErrorStream());
if(code==200||code==201)return new JSONObject(rep).getString("id");
throw new IOException("Drive upload HTTP "+code+" "+rep);
}finally{p.disconnect();}
}
private static void executerDocDrive(Context ctx,VideoJob job){
try{
if(job.sourcePath==null){job.sourcePath=copierSource(ctx,job);sauvegarderJobs(ctx);}
if(!job.uploaded){
if(job.path==null||job.token==null){
JSONObject init=postJsonAuth("https://tchadlychat-server.onrender.com/create-drive-upload",new JSONObject().put("fileSize",job.size).put("mimeType",job.mime).put("fileName",job.nom));
job.path=init.getString("uploadUrl");
job.token="drive";
sauvegarderJobs(ctx);
}
job.state="UPLOADING";
notifierUi();
String fileId=envoyerDriveResumable(job);
JSONObject fin=postJsonAuth("https://tchadlychat-server.onrender.com/finish-drive-upload",new JSONObject().put("fileId",fileId));
job.parts=fin.getString("url");
job.uploaded=true;
sauvegarderJobs(ctx);
}
job.state="SAVING";
sauvegarderJobs(ctx);
notifierUi();
enregistrerDocMulti(job,job.parts);
notifierServeur(job.id);
File f=new File(job.sourcePath);
if(f.exists())f.delete();
synchronized(JOBS){JOBS.remove(job);}
sauvegarderJobs(ctx);
notifierUi();
afficherToast(ctx,"Document envoyé.");
}catch(Exception e){
android.util.Log.e("VIDEO_UPLOAD","Echec document Drive: "+e.getMessage(),e);
if("PAUSED".equals(job.state)){sauvegarderJobs(ctx);notifierUi();return;}
job.attempts++;
if(job.attempts>=MAX_RETRIES){job.state="FAILED";}
else{job.state="QUEUED";job.retryAt=System.currentTimeMillis()+UPLOAD_RETRY_DELAY*Math.min(job.attempts,6);}
sauvegarderJobs(ctx);
notifierUi();
}
}
private static void enregistrerDocMulti(VideoJob job,String parts)throws Exception{
Map<String,Object> m=new HashMap<>();
m.put("sender",job.senderUid);m.put("receiver",job.receiverUid);m.put("text","Document");m.put("type","document");
m.put("videoUrl",parts);m.put("videoPath",job.id);m.put("videoMimeType",job.mime);m.put("videoSize",job.size);m.put("nom",job.nom);
m.put("timestamp",Timestamp.now());m.put("delivered",false);m.put("seen",false);m.put("deleted",false);
Tasks.await(FirebaseFirestore.getInstance().collection("private_messages").document(job.id).set(m),30,TimeUnit.SECONDS);
}
private static void uploadFichier(VideoJob job)throws Exception{
File f=new File(job.sourcePath);
if(!f.exists()||f.length()!=job.size)throw new IOException("Fichier temporaire introuvable");
String url=SUPABASE_URL+"/storage/v1/object/upload/sign/"+job.bucket+"/"+job.path+"?token="+URLEncoder.encode(job.token,"UTF-8");
HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
try{
c.setRequestMethod("PUT");c.setConnectTimeout(30000);c.setReadTimeout(180000);c.setDoOutput(true);c.setUseCaches(false);
c.setFixedLengthStreamingMode(job.size);
c.setRequestProperty("Content-Type",job.mime);
c.setRequestProperty("x-upsert","true");
long sent=0,derniere=0;
try(InputStream in=new FileInputStream(f);OutputStream out=c.getOutputStream()){
byte[] b=new byte[65536];int n;
while((n=in.read(b))!=-1){
out.write(b,0,n);
sent+=n;
if("PAUSED".equals(job.state))throw new IOException("PAUSE");
if(sent-derniere>=262144||sent==job.size){derniere=sent;job.sent=sent;notifierUi();}
}
out.flush();
}
int code=c.getResponseCode();
String rep=lireFlux(code>=200&&code<300?c.getInputStream():c.getErrorStream());
if(code<200||code>=300)throw new IOException("Upload HTTP "+code+" "+rep);
job.sent=job.size;
}finally{c.disconnect();}
}
private static void enregistrerMessageVideo(VideoJob job)throws Exception{
String videoUrl=SUPABASE_URL+"/storage/v1/object/public/"+job.bucket+"/"+job.path;
Map<String,Object> m=new HashMap<>();
m.put("sender",job.senderUid);m.put("receiver",job.receiverUid);m.put("text","Vidéo");m.put("type",job.kind);
m.put("videoUrl",videoUrl);m.put("videoPath",job.path);m.put("videoMimeType",job.mime);m.put("videoSize",job.size);m.put("nom",job.nom);
m.put("timestamp",Timestamp.now());m.put("delivered",false);m.put("seen",false);m.put("deleted",false);
Tasks.await(FirebaseFirestore.getInstance().collection("private_messages").document(job.id).set(m),30,TimeUnit.SECONDS);
}
private static void notifierUi(){
WeakReference<ChatActivity> r=ui;
ChatActivity a=r==null?null:r.get();
if(a!=null)MAIN.post(()->a.rafraichirBulleUpload());
}
private VideoJob jobAffiche(){
if(senderUid==null||receiverUid==null)return null;
synchronized(JOBS){
for(VideoJob j:JOBS)if(senderUid.equals(j.senderUid)&&receiverUid.equals(j.receiverUid))return j;
}
return null;
}
private int nombreEnFile(){
int n=0;
if(senderUid==null||receiverUid==null)return 0;
synchronized(JOBS){
for(VideoJob j:JOBS)if(senderUid.equals(j.senderUid)&&receiverUid.equals(j.receiverUid))n++;
}
return n;
}
private void reessayerJob(){
synchronized(JOBS){
for(VideoJob j:JOBS)if("FAILED".equals(j.state)){j.state="QUEUED";j.attempts=0;j.retryAt=0;}
}
sauvegarderJobs(getApplicationContext());
rafraichirBulleUpload();
traiterFile(getApplicationContext());
}
private void attacherBulleUpload(){
if(uploadBubble==null||layoutMessages==null||uploadBubble.getParent()!=null)return;
layoutMessages.addView(uploadBubble);
}
private void masquerBulleUpload(){
if(uploadBubble!=null&&uploadBubble.getParent()!=null)((ViewGroup)uploadBubble.getParent()).removeView(uploadBubble);
uploadBubble=null;uploadProgressBar=null;uploadProgressText=null;btnRetryUpload=null;btnPauseUpload=null;
}
private void creerBulleUpload(){
LinearLayout bulle=new LinearLayout(this);
bulle.setOrientation(LinearLayout.VERTICAL);
bulle.setPadding(dp(16),dp(10),dp(16),dp(8));
bulle.setBackground(formeBulle(Color.rgb(46,180,95),20));
int largeur=getResources().getDisplayMetrics().widthPixels;
bulle.setLayoutParams(new LinearLayout.LayoutParams(Math.min((int)(largeur*0.75f),largeur-dp(64)),-2));
TextView titre=new TextView(this);
titre.setText("Envoi de la vidéo");
uploadTitre=titre;
uploadTitre=titre;
titre.setTextColor(Color.WHITE);
titre.setTextSize(14);
titre.setTypeface(null,Typeface.BOLD);
bulle.addView(titre);
uploadProgressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
uploadProgressBar.setMax(1000);
LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(6));
pp.topMargin=dp(8);
bulle.addView(uploadProgressBar,pp);
uploadProgressText=new TextView(this);
uploadProgressText.setTextColor(Color.argb(210,255,255,255));
uploadProgressText.setTextSize(12);
uploadProgressText.setPadding(0,dp(6),0,dp(6));
bulle.addView(uploadProgressText);
LinearLayout boutons=new LinearLayout(this);
boutons.setOrientation(LinearLayout.HORIZONTAL);
boutons.setGravity(Gravity.END);
btnPauseUpload=new Button(this);
btnPauseUpload.setAllCaps(false);
btnPauseUpload.setTextSize(12);
btnPauseUpload.setOnClickListener(v->{VideoJob j=jobAffiche();if(j!=null&&"PAUSED".equals(j.state))reprendreJob();else mettreEnPause();});
boutons.addView(btnPauseUpload);
btnRetryUpload=new Button(this);
btnRetryUpload.setAllCaps(false);
btnRetryUpload.setTextSize(12);
btnRetryUpload.setText("↻ Réessayer");
btnRetryUpload.setVisibility(View.GONE);
btnRetryUpload.setOnClickListener(v->reessayerJob());
boutons.addView(btnRetryUpload);
bulle.addView(boutons);
LinearLayout row=new LinearLayout(this);
row.setOrientation(LinearLayout.HORIZONTAL);
row.setGravity(Gravity.END);
LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);
rp.setMargins(dp(8),dp(5),dp(8),dp(2));
row.setLayoutParams(rp);
row.addView(bulle);
uploadBubble=row;
}
private void mettreEnPause(){
VideoJob job=jobAffiche();
if(job==null)return;
synchronized(JOBS){if("UPLOADING".equals(job.state)||"QUEUED".equals(job.state))job.state="PAUSED";}
sauvegarderJobs(getApplicationContext());
rafraichirBulleUpload();
toast("Envoi en pause.");
}
private void reprendreJob(){
VideoJob job=jobAffiche();
if(job==null)return;
synchronized(JOBS){if("PAUSED".equals(job.state)){job.state="QUEUED";job.attempts=0;job.retryAt=0;}}
sauvegarderJobs(getApplicationContext());
rafraichirBulleUpload();
traiterFile(getApplicationContext());
}
private void ajouterBoutonDocument(){
if(!(btnEnvoyer.getParent() instanceof LinearLayout))return;
LinearLayout parent=(LinearLayout)btnEnvoyer.getParent();
int idx=parent.indexOfChild(btnEnvoyer);
TextView b=new TextView(this);
b.setText("📎");
b.setTextSize(22);
b.setGravity(Gravity.CENTER);
b.setTextColor(Color.WHITE);
GradientDrawable rond=new GradientDrawable();
rond.setShape(GradientDrawable.OVAL);
rond.setColor(Color.rgb(60,70,85));
b.setBackground(rond);
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(44),dp(44));
p.setMargins(dp(4),0,dp(4),0);
p.gravity=Gravity.CENTER_VERTICAL;
b.setLayoutParams(p);
b.setOnClickListener(v->choisirDocument());
parent.addView(b,idx);
}
private void choisirDocument(){
Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
i.addCategory(Intent.CATEGORY_OPENABLE);
i.setType("*/*");
i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
try{startActivityForResult(i,PICK_DOC);}catch(Exception e){toast("Impossible d'ouvrir les fichiers.");}
}
private void envoyerDocument(Uri uri){
if(uri==null||firestore==null||senderUid==null||receiverUid==null)return;
String nom="document";
Cursor c=null;
try{
c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null);
if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)nom=c.getString(i);}
}catch(Exception ignored){}finally{if(c!=null)c.close();}
long taille=obtenirTailleUri(uri);
if(taille<=0){toast("Impossible de lire le fichier.");return;}
if(taille>MAX_VIDEO_SIZE){toast("Le fichier dépasse 50 Mo.");return;}
String mime=getContentResolver().getType(uri);
if(mime==null||mime.isEmpty())mime="application/octet-stream";
try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
VideoJob job=new VideoJob();
job.id=firestore.collection("private_messages").document().getId();
job.uri=uri.toString();
job.mime=mime;
job.size=taille;
job.senderUid=senderUid;
job.receiverUid=receiverUid;
job.kind="document";
job.bucket="documents";
job.nom=nom;
job.state="QUEUED";
synchronized(JOBS){JOBS.add(job);}
sauvegarderJobs(getApplicationContext());
toast("Fichier ajouté à l'envoi.");
rafraichirBulleUpload();
traiterFile(getApplicationContext());
}
private static String extOf(VideoJob j){
if(!"document".equals(j.kind))return "mp4";
String n=j.nom==null?"":j.nom;
int i=n.lastIndexOf('.');
return i<0?"bin":n.substring(i+1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
}
private String iconeFichier(String nom){
String n=nom==null?"":nom.toLowerCase(Locale.ROOT);
if(n.endsWith(".pdf"))return "📕";
if(n.endsWith(".doc")||n.endsWith(".docx"))return "📘";
if(n.endsWith(".xls")||n.endsWith(".xlsx"))return "📗";
if(n.endsWith(".ppt")||n.endsWith(".pptx"))return "📙";
if(n.endsWith(".zip")||n.endsWith(".rar"))return "🗜";
if(n.endsWith(".mp3")||n.endsWith(".m4a")||n.endsWith(".wav"))return "🎵";
if(n.endsWith(".jpg")||n.endsWith(".jpeg")||n.endsWith(".png"))return "🖼";
if(n.endsWith(".mp4")||n.endsWith(".mkv")||n.endsWith(".avi"))return "🎞";
return "📄";
}
private LinearLayout creerCarteDocument(DocumentSnapshot d){
String url=safeString(d,"videoUrl");
String mime=safeString(d,"videoMimeType");
String nom=safeString(d,"nom");
if(nom==null||nom.isEmpty())nom="Document";
long taille=safeTimestamp(d,"videoSize");
LinearLayout carte=new LinearLayout(this);
carte.setOrientation(LinearLayout.VERTICAL);
carte.setPadding(dp(12),dp(10),dp(12),dp(10));
carte.setBackground(formeBulle(Color.rgb(35,35,35),12));
TextView icone=new TextView(this);
icone.setText(iconeFichier(nom));
icone.setTextSize(28);
TextView titre=new TextView(this);
titre.setText(nom);
titre.setTextColor(Color.WHITE);
titre.setTextSize(14);
titre.setMaxLines(2);
TextView info=new TextView(this);
info.setText(String.format(Locale.FRANCE,"%.2f Mo",taille/1048576.0));
info.setTextColor(Color.LTGRAY);
info.setTextSize(12);
TextView ouvrir=new TextView(this);
ouvrir.setText("▶ Ouvrir le fichier");
ouvrir.setTextColor(Color.WHITE);
ouvrir.setTextSize(13);
ouvrir.setPadding(0,dp(6),0,0);
carte.addView(icone);
carte.addView(titre);
carte.addView(info);
carte.addView(ouvrir);
final String fNom=nom;
final String fMime=(mime==null||mime.isEmpty())?"application/octet-stream":mime;
TextView dlDoc=new TextView(this);
dlDoc.setText("⬇ Enregistrer dans le téléphone");
dlDoc.setTextColor(Color.WHITE);
dlDoc.setTextSize(13);
dlDoc.setPadding(0,dp(6),0,0);
if(url!=null&&!url.isEmpty())dlDoc.setOnClickListener(v->telechargerDocument(url,fNom,fMime));
carte.addView(dlDoc);
if(url!=null&&!url.isEmpty()){
final String u=url;
final String m=(mime==null||mime.isEmpty())?"*/*":mime;
carte.setOnClickListener(v->ouvrirDocument(u,m));
}
return carte;
}
private void ouvrirDocument(String url,String mime){
if(VideoCache.existe(getApplicationContext(),url)){lancerOuverture(url,mime);return;}
toast("Téléchargement en cours...");
VideoCache.telecharger(getApplicationContext(),url,new VideoCache.Callback(){
@Override
public void onFini(java.io.File f){lancerOuverture(url,mime);}
@Override
public void onErreur(String msg){MAIN.post(()->toast("Téléchargement échoué."));}
});
}
private void lancerOuverture(String url,String mime){
MAIN.post(()->{
try{
java.io.File f=VideoCache.fichier(getApplicationContext(),url);
Uri u=androidx.core.content.FileProvider.getUriForFile(ChatActivity.this,"com.chadrack.tchadlychat.fileprovider",f);
Intent i=new Intent(Intent.ACTION_VIEW);
i.setDataAndType(u,mime);
i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
startActivity(Intent.createChooser(i,"Ouvrir avec"));
}catch(Exception e){toast("Impossible d'ouvrir ce fichier.");}
});
}
private void telechargerDocument(String url,String nom,String mime){
toast("Enregistrement en cours...");
if(VideoCache.existe(getApplicationContext(),url)){mediaExecutor.execute(()->exporterDocEtAfficher(url,nom,mime));return;}
VideoCache.telecharger(getApplicationContext(),url,new VideoCache.Callback(){
@Override
public void onFini(java.io.File f){exporterDocEtAfficher(url,nom,mime);}
@Override
public void onErreur(String msg){MAIN.post(()->toast("Téléchargement échoué."));}
});
}
private void exporterDocEtAfficher(String url,String nom,String mime){
String chemin=ExportVideo.exporter(getApplicationContext(),url,nom,mime);
MAIN.post(()->toast(chemin==null?"Enregistrement impossible.":"Fichier enregistré : "+chemin));
}
private void rafraichirBulleUpload(){
if(!activityActive())return;
VideoJob job=jobAffiche();
if(job==null){masquerBulleUpload();return;}
if(uploadBubble==null)creerBulleUpload();
attacherBulleUpload();
long totalOctets=0,envoyesOctets=0;
int nb=0;
synchronized(JOBS){
for(VideoJob j:JOBS){
if(senderUid.equals(j.senderUid)&&receiverUid.equals(j.receiverUid)){
nb++;
long taille=Math.max(0L,j.size);
totalOctets+=taille;
long fait=("SAVING".equals(j.state)||j.uploaded)?taille:Math.min(Math.max(0L,j.sent),taille);
envoyesOctets+=fait;
}
}
}
long total=Math.max(1L,totalOctets);
boolean pause="PAUSED".equals(job.state);
boolean doc="document".equals(job.kind);
String etat;
if("FAILED".equals(job.state))etat="Échec de l'envoi";
else if(pause)etat="En pause";
else if("SAVING".equals(job.state))etat="Enregistrement…";
else if("QUEUED".equals(job.state)&&job.retryAt>System.currentTimeMillis())etat="Nouvelle tentative bientôt…";
else if("QUEUED".equals(job.state))etat="En attente…";
else etat=doc?"Envoi du document…":"Envoi de la vidéo…";
if(uploadTitre!=null)uploadTitre.setText(doc?"Envoi du document":"Envoi de la vidéo");
btnRetryUpload.setVisibility("FAILED".equals(job.state)?View.VISIBLE:View.GONE);
btnPauseUpload.setVisibility(("FAILED".equals(job.state)||"SAVING".equals(job.state))?View.GONE:View.VISIBLE);
btnPauseUpload.setText(pause?"▶ Reprendre":"⏸ Pause");
String pourcentage=String.format(Locale.FRANCE,"%.1f%%",envoyesOctets*100.0/total);
String taille=String.format(Locale.FRANCE,"%.2f / %.2f Mo",envoyesOctets/1048576.0,totalOctets/1048576.0);
String ligneFile=nb>1?"\n"+nb+" envois dans la file":"";
uploadProgressBar.setProgress((int)Math.min(1000L,envoyesOctets*1000L/total));
uploadProgressText.setText(etat+" · "+pourcentage+"\n"+taille+ligneFile);
}
private void ouvrirProfil(){
Intent i=new Intent(this,ProfilUtilisateurActivity.class);
i.putExtra("uid",receiverUid);
i.putExtra("pseudo",receiverPseudo);
startActivity(i);
}
private long derniereSaisieEnvoyee=0;
private ListenerRegistration saisieListener;
private String replyPreview,filtreRecherche;
private LinearLayout reponseBar;
private TextView tvReponse;
private final Runnable effacerSaisie=()->afficherSaisie(false);
private void signalerSaisie(){
if(firestore==null||senderUid==null||receiverUid==null)return;
long now=System.currentTimeMillis();
if(now-derniereSaisieEnvoyee<2000L)return;
derniereSaisieEnvoyee=now;
Map<String,Object> m=new HashMap<>();
m.put("at",now);
firestore.collection("typing").document(senderUid+"_"+receiverUid).set(m);
}
private void ecouterSaisie(){
if(firestore==null||senderUid==null||receiverUid==null)return;
saisieListener=firestore.collection("typing").document(receiverUid+"_"+senderUid).addSnapshotListener((d,e)->{
if(d==null||!d.exists())return;
Object o=d.get("at");
if(o instanceof Number&&System.currentTimeMillis()-((Number)o).longValue()<5000L){
afficherSaisie(true);
MAIN.removeCallbacks(effacerSaisie);
MAIN.postDelayed(effacerSaisie,3000L);
}
});
}
private void afficherSaisie(boolean enCours){
if(tvNomUtilisateur==null||receiverPseudo==null)return;
tvNomUtilisateur.setText(enCours?receiverPseudo+" · en train d'écrire…":receiverPseudo);
}
private void choisirReaction(DocumentSnapshot d){
String[] em={"👍","❤️","😂","😮","😢"};
new android.app.AlertDialog.Builder(this).setTitle("Réagir").setItems(em,(x,w)->reagir(d.getId(),em[w])).show();
}
private void reagir(String msgId,String emoji){
if(firestore==null||senderUid==null)return;
firestore.collection("private_messages").document(msgId).update("reactions."+senderUid,emoji)
.addOnFailureListener(e->toast("Réaction impossible."));
}
private void ajouterReactions(LinearLayout bubble,DocumentSnapshot d){
Object o=d.get("reactions");
if(!(o instanceof Map))return;
Map<?,?> r=(Map<?,?>)o;
if(r.isEmpty())return;
StringBuilder sb=new StringBuilder();
for(Object v:r.values())sb.append(v).append(" ");
TextView t=new TextView(this);
t.setText(sb.toString().trim());
t.setTextSize(16);
t.setPadding(0,dp(4),0,0);
bubble.addView(t);
}
private void preparerReponse(DocumentSnapshot d){
String type=safeString(d,"type");
String apercu;
if("image".equals(type))apercu="📷 Photo";
else if("video".equals(type))apercu="🎥 Vidéo";
else if("audio".equals(type))apercu="🎤 Message vocal";
else if("document".equals(type))apercu="📄 "+(safeString(d,"nom")==null?"Document":safeString(d,"nom"));
else{String t=safeString(d,"text");apercu=t==null?"":t;}
if(apercu.length()>60)apercu=apercu.substring(0,60)+"…";
replyPreview=apercu;
afficherBarreReponse();
}
private void afficherBarreReponse(){
if(replyPreview==null){if(reponseBar!=null)reponseBar.setVisibility(View.GONE);return;}
if(reponseBar==null){
reponseBar=new LinearLayout(this);
reponseBar.setOrientation(LinearLayout.HORIZONTAL);
reponseBar.setGravity(Gravity.CENTER_VERTICAL);
reponseBar.setBackgroundColor(Color.rgb(30,40,58));
reponseBar.setPadding(dp(12),dp(8),dp(8),dp(8));
tvReponse=new TextView(this);
tvReponse.setTextColor(Color.rgb(190,205,225));
tvReponse.setTextSize(14);
reponseBar.addView(tvReponse,new LinearLayout.LayoutParams(0,-2,1f));
TextView x=new TextView(this);
x.setText("✕");
x.setTextColor(Color.WHITE);
x.setTextSize(18);
x.setPadding(dp(12),0,dp(8),0);
x.setOnClickListener(v->{replyPreview=null;afficherBarreReponse();});
reponseBar.addView(x);
View barreSaisie=(View)btnEnvoyer.getParent();
ViewGroup parent=(ViewGroup)barreSaisie.getParent();
parent.addView(reponseBar,parent.indexOfChild(barreSaisie));
}
tvReponse.setText("↩ "+replyPreview);
reponseBar.setVisibility(View.VISIBLE);
}
private void ajouterReponse(Map<String,Object> m){
if(replyPreview==null)return;
m.put("replyPreview",replyPreview);
replyPreview=null;
afficherBarreReponse();
}
private void ajouterCitation(LinearLayout bubble,DocumentSnapshot d){
String c=safeString(d,"replyPreview");
if(c==null||c.isEmpty())return;
TextView t=new TextView(this);
t.setText("↩ "+c);
t.setTextColor(Color.rgb(220,235,225));
t.setTextSize(13);
t.setPadding(dp(8),dp(4),dp(8),dp(4));
t.setBackgroundColor(Color.argb(70,0,0,0));
bubble.addView(t,0);
}
private TextView creerBoutonRecherche(){
TextView b=new TextView(this);
b.setText("🔍");
b.setTextSize(20);
b.setGravity(Gravity.CENTER);
GradientDrawable rond=new GradientDrawable();
rond.setShape(GradientDrawable.OVAL);
rond.setColor(Color.rgb(60,70,85));
b.setBackground(rond);
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(44),dp(44));
p.setMargins(dp(6),0,0,0);
b.setLayoutParams(p);
b.setOnClickListener(v->ouvrirRecherche());
return b;
}
private void ouvrirRecherche(){
EditText champRecherche=new EditText(this);
champRecherche.setHint("Mot ou phrase à chercher");
champRecherche.setText(filtreRecherche==null?"":filtreRecherche);
new android.app.AlertDialog.Builder(this).setTitle("Rechercher dans la discussion")
.setView(champRecherche)
.setPositiveButton("Chercher",(x,w)->{
String f=champRecherche.getText().toString().trim().toLowerCase(Locale.getDefault());
filtreRecherche=f.isEmpty()?null:f;
afficherMessagesCombines();
})
.setNeutralButton("Tout afficher",(x,w)->{filtreRecherche=null;afficherMessagesCombines();})
.setNegativeButton("Annuler",null)
.show();
}
private boolean correspondRecherche(DocumentSnapshot d){
String t=safeString(d,"text");
String c=safeString(d,"replyPreview");
String nom=safeString(d,"nom");
String tout=((t==null?"":t)+" "+(c==null?"":c)+" "+(nom==null?"":nom)).toLowerCase(Locale.getDefault());
return tout.contains(filtreRecherche);
}
private void styliserBarreSaisie(){
try{
ViewGroup barre=(ViewGroup)etMessage.getParent();
barre.setBackgroundColor(Color.rgb(8,22,40));
barre.setPadding(dp(10),dp(8),dp(10),dp(8));
GradientDrawable champ=new GradientDrawable();
champ.setCornerRadius(dp(24));
champ.setColor(Color.rgb(18,45,80));
champ.setStroke(dp(1),Color.rgb(40,85,130));
etMessage.setBackground(champ);
etMessage.setPadding(dp(16),dp(10),dp(16),dp(10));
etMessage.setTextColor(Color.WHITE);
etMessage.setHintTextColor(Color.rgb(120,150,185));
GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(30,144,255),Color.rgb(138,43,226)});
grad.setCornerRadius(dp(14));
btnImage.setBackground(grad);
btnImage.setLayoutParams(new LinearLayout.LayoutParams(dp(46),dp(46)));
GradientDrawable mic=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(0,170,255),Color.rgb(0,90,230)});
mic.setShape(GradientDrawable.OVAL);
btnEnvoyer.setBackground(mic);
btnEnvoyer.setTextColor(Color.WHITE);
btnEnvoyer.setLayoutParams(new LinearLayout.LayoutParams(dp(50),dp(50)));
GradientDrawable pc=new GradientDrawable();
pc.setShape(GradientDrawable.OVAL);
pc.setColor(Color.rgb(25,40,62));
for(int i=0;i<barre.getChildCount();i++){
View v=barre.getChildAt(i);
if(v instanceof TextView&&"📎".contentEquals(((TextView)v).getText())){
v.setBackground(pc);
v.setLayoutParams(new LinearLayout.LayoutParams(dp(46),dp(46)));
}
}
View sep=new View(this);
sep.setBackgroundColor(Color.rgb(40,70,100));
barre.addView(sep,barre.indexOfChild(etMessage),new LinearLayout.LayoutParams(dp(1),dp(28)));
}catch(Exception ignored){}
}
private String idPaire(String a,String b){return a.compareTo(b)<0?a+"_"+b:b+"_"+a;}
private String statutDemande="none",demandeFrom=null;
private com.google.firebase.firestore.ListenerRegistration demandeListener;
private boolean amiAccepte=false;
private com.google.firebase.firestore.ListenerRegistration amiListener;
private void ecouterDemande(){
if(firestore==null||senderUid==null||receiverUid==null)return;
if(demandeListener!=null)demandeListener.remove();
if(amiListener!=null)amiListener.remove();
demandeListener=firestore.collection("chat_requests").document(idPaire(senderUid,receiverUid)).addSnapshotListener((d,e)->{
if(d==null||!d.exists()){statutDemande="none";demandeFrom=null;}
else{
String st=d.getString("status");
statutDemande=st==null?"none":st;
demandeFrom=d.getString("from");
}
afficherMessagesCombines();
});
}
private void ecouterAmi(){
if(firestore==null||senderUid==null||receiverUid==null)return;
if(amiListener!=null)amiListener.remove();
amiListener=firestore.collection("friend_requests").document(idPaire(senderUid,receiverUid)).addSnapshotListener((d,e)->{
amiAccepte=d!=null&&d.exists()&&"accepted".equals(d.getString("status"));
afficherMessagesCombines();
});
}
private void creerDemandeSiBesoin(){
if(firestore==null||senderUid==null||receiverUid==null)return;
final String id=idPaire(senderUid,receiverUid);
firestore.collection("chat_requests").document(id).get().addOnSuccessListener(d->{
if(d.exists())return;
Map<String,Object> m=new HashMap<>();
m.put("from",senderUid);
m.put("to",receiverUid);
m.put("status","pending");
m.put("createdAt",Timestamp.now());
firestore.collection("chat_requests").document(id).set(m);
});
}
private boolean messageVisible(DocumentSnapshot d){
return true;
}
private void afficherCarteDemande(){
if(amiAccepte||demandeFrom==null||demandeFrom.equals(senderUid)||!"pending".equals(statutDemande))return;
LinearLayout carte=new LinearLayout(this);
carte.setOrientation(LinearLayout.VERTICAL);
carte.setPadding(dp(14),dp(12),dp(14),dp(12));
carte.setBackground(formeBulle(Color.rgb(30,40,58),14));
TextView t=new TextView(this);
t.setText(receiverPseudo+" veut de discuter avec vous");
t.setTextColor(Color.WHITE);
t.setTextSize(15);
carte.addView(t);
LinearLayout boutons=new LinearLayout(this);
boutons.setPadding(0,dp(10),0,0);
Button acc=new Button(this);
acc.setText("Accepter");
acc.setAllCaps(false);
acc.setTextColor(Color.WHITE);
acc.setBackgroundColor(Color.rgb(46,180,95));
acc.setOnClickListener(v->changerDemande("accepted"));
boutons.addView(acc,new LinearLayout.LayoutParams(0,dp(44),1f));
Button ref=new Button(this);
ref.setText("Refuser");
ref.setAllCaps(false);
ref.setTextColor(Color.WHITE);
ref.setBackgroundColor(Color.rgb(190,45,55));
ref.setOnClickListener(v->changerDemande("rejected"));
LinearLayout.LayoutParams pr=new LinearLayout.LayoutParams(0,dp(44),1f);
pr.setMargins(dp(8),0,0,0);
boutons.addView(ref,pr);
carte.addView(boutons);
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
lp.setMargins(0,dp(10),0,dp(10));
layoutMessages.addView(carte,lp);
}
private void changerDemande(String statut){
if(firestore==null||senderUid==null||receiverUid==null)return;
firestore.collection("chat_requests").document(idPaire(senderUid,receiverUid)).update("status",statut)
.addOnFailureListener(e->Toast.makeText(this,"Action impossible.",Toast.LENGTH_SHORT).show());
}
private void envoyerImage(Uri uri,String mime){
if(uri==null||firestore==null||senderUid==null||receiverUid==null)return;
final String cible=receiverUid;
try{mediaExecutor.execute(()->{
try{
BitmapFactory.Options options=new BitmapFactory.Options();
options.inJustDecodeBounds=true;
try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Image inaccessible");BitmapFactory.decodeStream(in,null,options);}
options.inSampleSize=1;
while(options.outWidth/options.inSampleSize>1280||options.outHeight/options.inSampleSize>1280)options.inSampleSize*=2;
options.inJustDecodeBounds=false;
Bitmap bitmap;
try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Image inaccessible");bitmap=BitmapFactory.decodeStream(in,null,options);}
if(bitmap==null)throw new IOException("Image invalide");
ByteArrayOutputStream out=new ByteArrayOutputStream();
bitmap.compress(Bitmap.CompressFormat.JPEG,75,out);
bitmap.recycle();
String encoded=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
if(encoded.length()>900000){toast("Image trop volumineuse. Choisissez une image plus petite.");return;}
Map<String,Object> m=new HashMap<>();
m.put("sender",senderUid);m.put("receiver",cible);m.put("text","Image");m.put("type","image");m.put("imageBase64",encoded);m.put("timestamp",Timestamp.now());m.put("delivered",false);m.put("seen",false);m.put("deleted",false);
runOnUiThread(()->firestore.collection("private_messages").add(m).addOnSuccessListener(r->envoyerNotification(r.getId())).addOnFailureListener(e->toast("Échec de l'envoi de l'image.")));
}catch(Exception|OutOfMemoryError e){toast("Impossible de préparer l'image.");}
});}catch(Exception e){toast("Service d'envoi indisponible.");}
}
private void annulerNotificationsChat(){
if(receiverUid==null)return;
try{
android.app.NotificationManager nm=(android.app.NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
if(nm==null)return;
for(android.service.notification.StatusBarNotification sbn:nm.getActiveNotifications()){
if(("chat_"+receiverUid).equals(sbn.getTag()))nm.cancel(sbn.getTag(),sbn.getId());
}
}catch(Exception ignored){}
}
private void marquerRecusCommeVus(){
if(!premierPlan||firestore==null)return;
if(!getSharedPreferences("tchadly_prefs",MODE_PRIVATE).getBoolean("accuses",true))return;
List<DocumentSnapshot> liste;
synchronized(receivedDocuments){liste=new ArrayList<>(receivedDocuments.values());}
for(DocumentSnapshot d:liste){
if(safeBoolean(d,"seen"))continue;
Map<String,Object> updates=new HashMap<>();
updates.put("delivered",true);updates.put("seen",true);
d.getReference().update(updates);
}
}
private void chargerMessages(){
if(senderUid==null&&FirebaseAuth.getInstance().getCurrentUser()!=null)senderUid=FirebaseAuth.getInstance().getCurrentUser().getUid();
if(firestore==null)firestore=FirebaseFirestore.getInstance();
if(firestore==null||senderUid==null||receiverUid==null)return;
if(sentMessagesListener!=null)sentMessagesListener.remove();
if(receivedMessagesListener!=null)receivedMessagesListener.remove();
sentMessagesListener=firestore.collection("private_messages")
.whereEqualTo("sender",senderUid)
.whereEqualTo("receiver",receiverUid)
.addSnapshotListener((s,e)->{
if(e!=null){erreurMessages(e);return;}
if(s==null)return;
synchronized(sentDocuments){sentDocuments.clear();for(DocumentSnapshot d:s.getDocuments())sentDocuments.put(d.getId(),d);}
afficherMessagesCombines();
});
receivedMessagesListener=firestore.collection("private_messages")
.whereEqualTo("sender",receiverUid)
.whereEqualTo("receiver",senderUid)
.addSnapshotListener((s,e)->{
if(e!=null){erreurMessages(e);return;}
if(s==null)return;
synchronized(receivedDocuments){receivedDocuments.clear();for(DocumentSnapshot d:s.getDocuments())receivedDocuments.put(d.getId(),d);}
afficherMessagesCombines();
marquerRecusCommeVus();
});
}
private void erreurMessages(final Exception e){
runOnUiThread(()->toast("Erreur messages: "+(e.getMessage()==null?"inconnue":e.getMessage())));
}
private String dernierJourAffiche;
private void sauverBrouillon(){
if(etMessage==null||receiverUid==null)return;
getSharedPreferences("tchadly_brouillons",MODE_PRIVATE).edit().putString(receiverUid,etMessage.getText().toString()).apply();
}
private void restaurerBrouillon(){
if(etMessage==null||receiverUid==null)return;
String b=getSharedPreferences("tchadly_brouillons",MODE_PRIVATE).getString(receiverUid,"");
if(b!=null&&!b.isEmpty()&&etMessage.getText().length()==0){etMessage.setText(b);etMessage.setSelection(b.length());}
}
private void ajouterSeparateurJour(DocumentSnapshot d){
long ts=safeTimestamp(d,"timestamp");
if(ts<=0L)return;
SimpleDateFormat cle=new SimpleDateFormat("yyyyMMdd",Locale.FRANCE);
String jour=cle.format(new Date(ts));
if(jour.equals(dernierJourAffiche))return;
dernierJourAffiche=jour;
Calendar hier=Calendar.getInstance();
hier.add(Calendar.DAY_OF_YEAR,-1);
String libelle;
if(jour.equals(cle.format(new Date())))libelle="Aujourd'hui";
else if(jour.equals(cle.format(hier.getTime())))libelle="Hier";
else libelle=new SimpleDateFormat("dd/MM/yyyy",Locale.FRANCE).format(new Date(ts));
TextView t=new TextView(this);
t.setText(libelle);
t.setTextColor(Color.rgb(150,165,185));
t.setTextSize(12);
t.setGravity(Gravity.CENTER);
t.setBackground(formeBulle(Color.rgb(25,35,52),12));
t.setPadding(dp(12),dp(4),dp(12),dp(4));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT);
p.gravity=Gravity.CENTER_HORIZONTAL;
p.setMargins(0,dp(10),0,dp(4));
layoutMessages.addView(t,p);
}
private String messageFavori;
private void defilerVersFavori(){
if(messageFavori==null||layoutMessages==null)return;
for(int i=0;i<layoutMessages.getChildCount();i++){
View v=layoutMessages.getChildAt(i);
if(v.getTag()!=null&&messageFavori.equals(v.getTag().toString())){
final int y=v.getTop();
scrollMessages.post(()->scrollMessages.smoothScrollTo(0,y));
return;
}
}
}
private void afficherMessagesCombines(){
if(!activityActive())return;
final Map<String,DocumentSnapshot> combined=new HashMap<>();
synchronized(sentDocuments){combined.putAll(sentDocuments);}
synchronized(receivedDocuments){combined.putAll(receivedDocuments);}
final List<DocumentSnapshot> list=filtrerSysteme(new ArrayList<>(combined.values()));
Collections.sort(list,(x,y)->Long.compare(safeTimestamp(x,"timestamp"),safeTimestamp(y,"timestamp")));
runOnUiThread(()->{
if(!activityActive()||layoutMessages==null)return;
layoutMessages.removeAllViews();
dernierJourAffiche=null;
for(DocumentSnapshot d:list){
ajouterSeparateurJour(d);
try{afficherBulleMessage(d);}
catch(Exception ex){android.util.Log.e("CHAT_MSG","Bulle: "+ex.getMessage(),ex);}
}
afficherCarteDemande();
rafraichirBulleUpload();
if(messageFavori!=null){defilerVersFavori();messageFavori=null;}else{scrollMessages.post(()->scrollMessages.fullScroll(View.FOCUS_DOWN));}
});
}
private List<DocumentSnapshot> filtrerSysteme(List<DocumentSnapshot> l){
boolean reel=false;
for(DocumentSnapshot d:l)if(!"system".equals(safeString(d,"type"))&&!safeBoolean(d,"deleted"))reel=true;
if(!reel)return l;
List<DocumentSnapshot> r=new ArrayList<>();
for(DocumentSnapshot d:l)if(!"system".equals(safeString(d,"type")))r.add(d);
return r;
}
private void afficherSysteme(String t){
TextView v=new TextView(this);
v.setText(t==null?"":t);
v.setTextColor(Color.rgb(150,165,185));
v.setTextSize(12);
v.setGravity(Gravity.CENTER);
v.setBackground(formeBulle(Color.rgb(25,35,52),12));
v.setPadding(dp(12),dp(6),dp(12),dp(6));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT);
p.gravity=Gravity.CENTER_HORIZONTAL;
p.setMargins(0,dp(10),0,dp(10));
layoutMessages.addView(v,p);
}
private void masquerSysteme(){
if(firestore==null||senderUid==null||receiverUid==null)return;
firestore.collection("private_messages").document("sys_"+idPaire(senderUid,receiverUid)).update("cache",true);
}
private void afficherBulleMessage(DocumentSnapshot d){
if(masqueePourMoi(d))return;
if(!messageVisible(d))return;
if("system".equals(safeString(d,"type"))){if(!safeBoolean(d,"cache"))afficherSysteme(safeString(d,"text"));return;}
if("system".equals(safeString(d,"type"))){if(!safeBoolean(d,"cache"))afficherSysteme(safeString(d,"text"));return;}
String sender=safeString(d,"sender");
String type=safeString(d,"type");
String text=safeString(d,"text");
boolean mine=sender!=null&&sender.equals(senderUid);
long timestamp=safeTimestamp(d,"timestamp");
if(safeBoolean(d,"deleted")){afficherMessageSupprime(mine,timestamp);return;}
if(filtreRecherche!=null&&!correspondRecherche(d))return;
if("video".equals(type)){
String checkLink=safeString(d,"videoUrl");
if(checkLink==null||checkLink.trim().isEmpty())return;
}
LinearLayout layout=creerMessageLayout(mine);
LinearLayout bubble=creerBubble(mine);
ajouterCitation(bubble,d);
if(safeBoolean(d,"transfere")){TextView trf=new TextView(this);trf.setText("↪ Transféré");trf.setTextColor(Color.argb(200,255,255,255));trf.setTextSize(11);trf.setTypeface(null,Typeface.ITALIC);bubble.addView(trf);}
if("image".equals(type)){
String encoded=safeString(d,"imageBase64");
if(encoded!=null&&!encoded.isEmpty()){
Bitmap bitmap=obtenirMiniature(d.getId(),encoded);
if(bitmap!=null){
bubble.setMinimumWidth(dp(220));
ImageView image=new ImageView(this);
image.setImageBitmap(bitmap);
image.setScaleType(ImageView.ScaleType.CENTER_CROP);
image.setBackgroundColor(Color.LTGRAY);
bubble.addView(image,new LinearLayout.LayoutParams(-1,dp(220)));
image.setOnClickListener(v->ouvrirPhoto(encoded));
}
}
}else if("video".equals(type)){
final String videoLink=safeString(d,"videoUrl");
bubble.addView(VideoThumb.creer(this,videoLink,70,v->ouvrirVideo(videoLink)));
TextView dl=new TextView(this);
dl.setTextColor(Color.WHITE);
dl.setTextSize(13);
dl.setPadding(0,dp(6),0,dp(2));
dl.setText("⬇ Enregistrer dans le téléphone");
dl.setOnClickListener(v->telechargerVideo(videoLink));
bubble.addView(dl);
}else if("document".equals(type)){bubble.addView(creerCarteDocument(d));}else if("audio".equals(type)){
bubble.addView(creerBulleAudio(d.getId(),safeString(d,"audioBase64"),safeTimestamp(d,"audioDuree")));
}else{
TextView content=new TextView(this);
content.setText(text==null?"":text);
content.setTextColor(Color.WHITE);
content.setTextSize(16);
LienUtil.ajouterTexte(this,bubble,text);
}
ajouterReactions(bubble,d);
ajouterInfos(bubble,mine,timestamp,safeBoolean(d,"delivered"),safeBoolean(d,"seen"),safeBoolean(d,"edited"),d.getMetadata().hasPendingWrites());
layout.addView(bubble);
layout.setTag(d.getId());
layoutMessages.addView(layout);
bubble.setOnLongClickListener(v->{afficherActionsMessage(d);return true;});
attacherGlissementReponse(bubble,d);
}
private void attacherGlissementReponse(final View v,final DocumentSnapshot d){
final float[] debut=new float[2];
final boolean[] glisse=new boolean[1];
final float seuil=dp(70);
final float max=dp(90);
v.setOnTouchListener((view,ev)->{
int action=ev.getActionMasked();
if(action==MotionEvent.ACTION_DOWN){debut[0]=ev.getRawX();debut[1]=ev.getRawY();glisse[0]=false;return false;}
if(action==MotionEvent.ACTION_MOVE){
float dx=ev.getRawX()-debut[0];
float dy=Math.abs(ev.getRawY()-debut[1]);
if(!glisse[0]){
if(dx<=dp(12)||dy>dx)return false;
glisse[0]=true;
view.getParent().requestDisallowInterceptTouchEvent(true);
}
float t=Math.max(0f,Math.min(dx,max));
view.setTranslationX(t);
return true;
}
if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
boolean etait=glisse[0];
boolean declenche=etait&&view.getTranslationX()>=seuil;
glisse[0]=false;
view.animate().translationX(0f).setDuration(180).start();
if(declenche)preparerReponse(d);
return etait;
}
return glisse[0];
});
}
private void afficherActionsMessage(DocumentSnapshot d){
boolean mine=senderUid.equals(safeString(d,"sender"));
boolean texte="text".equals(safeString(d,"type"));
List<String> actions=new ArrayList<>();
if(texte)actions.add("Copier");
if(mine&&texte)actions.add("Modifier");
actions.add("Réagir");
actions.add("Répondre");
actions.add("⭐ Favori");
actions.add("Transférer");
actions.add("Supprimer");
new AlertDialog.Builder(this).setItems(actions.toArray(new String[0]),(dialog,which)->{
String action=actions.get(which);
if("Copier".equals(action))copierMessage(d);
else if("Modifier".equals(action))preparerModification(d);
else if("Réagir".equals(action))choisirReaction(d);
else if("Répondre".equals(action))preparerReponse(d);
else if("⭐ Favori".equals(action))basculerFavori(d);
else if("Transférer".equals(action))transfererMessage(d);
else if(mine)choisirSuppression(d);
else supprimerPourTous(d);
}).show();
}
private void basculerFavori(DocumentSnapshot d){
String texte=safeString(d,"text");
if(texte==null||texte.isEmpty())texte="Message";
boolean ajoute=Favoris.basculer(this,d.getId(),texte,receiverUid);
toast(ajoute?"Ajouté aux favoris.":"Retiré des favoris.");
}
private void transfererMessage(DocumentSnapshot d){
Intent i=new Intent(this,DiscussionsActivity.class);
i.putExtra("mode","transfert");
i.putExtra("messageId",d.getId());
startActivity(i);
}
private void copierMessage(DocumentSnapshot d){
String text=safeString(d,"text");
if(text==null)text="";
ClipboardManager clipboard=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
if(clipboard!=null){clipboard.setPrimaryClip(ClipData.newPlainText("message",text));toast("Copié.");}
}
private void preparerModification(DocumentSnapshot d){
editingMessageId=d.getId();
etMessage.setText(safeString(d,"text"));
etMessage.setSelection(etMessage.length());
mettreBoutonEnvoyer();
}
private void choisirSuppression(DocumentSnapshot d){
new AlertDialog.Builder(this)
.setTitle("Supprimer le message")
.setPositiveButton("Pour tous",(x,w)->supprimerPourTous(d))
.setNegativeButton("Pour vous",(x,w)->supprimerPourMoi(d))
.setNeutralButton("Annuler",null)
.show();
}
private void supprimerPourMoi(DocumentSnapshot d){
firestore.collection("private_messages").document(d.getId())
.update("hiddenFor",FieldValue.arrayUnion(senderUid))
.addOnFailureListener(e->toast("Suppression impossible."));
}
private void supprimerPourTous(DocumentSnapshot d){
firestore.collection("private_messages").document(d.getId())
.update("deleted",true,"deletedAt",Timestamp.now())
.addOnFailureListener(e->toast("Suppression impossible."));
}
private boolean masqueePourMoi(DocumentSnapshot d){
Object o=d.get("hiddenFor");
return o instanceof List && ((List<?>)o).contains(senderUid);
}
private void ouvrirPhoto(String encoded){
if(encoded==null||encoded.isEmpty()){toast("Image indisponible.");return;}
try{Intent i=new Intent(this,PhotoViewerActivity.class);i.putExtra("imageBase64",encoded);startActivity(i);}catch(Exception e){toast("Impossible d'ouvrir l'image.");}
}
private void ouvrirVideo(String link){
if(link==null||link.trim().isEmpty()){toast("Lien vidéo indisponible.");return;}
try{Intent i=new Intent(this,VideoPlayerActivity.class);i.putExtra("videoUrl",link);startActivity(i);}catch(Exception e){toast("Impossible d'ouvrir la vidéo.");}
}
private String idLecture;
private boolean audioEnPause=false;
private LinearLayout creerBulleAudio(String msgId,String encoded,long dureeMs){
LinearLayout row=new LinearLayout(this);
row.setOrientation(LinearLayout.HORIZONTAL);
row.setGravity(Gravity.CENTER_VERTICAL);
row.setLayoutParams(new LinearLayout.LayoutParams(dp(240),LinearLayout.LayoutParams.WRAP_CONTENT));
TextView btn=new TextView(this);
btn.setText(msgId.equals(idLecture)&&!audioEnPause?"⏸":"▶");
btn.setTextColor(Color.WHITE);
btn.setTextSize(18);
btn.setGravity(Gravity.CENTER);
GradientDrawable rond=new GradientDrawable();
rond.setShape(GradientDrawable.OVAL);
rond.setColor(Color.rgb(20,110,60));
btn.setBackground(rond);
LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(40),dp(40));
bp.setMargins(0,0,dp(8),0);
btn.setLayoutParams(bp);
btn.setOnClickListener(v->basculerAudio(msgId,encoded,btn));
row.addView(btn);
LinearLayout ondes=new LinearLayout(this);
ondes.setOrientation(LinearLayout.HORIZONTAL);
ondes.setGravity(Gravity.CENTER_VERTICAL);
Random r=new Random(msgId.hashCode());
for(int i=0;i<30;i++){
View barre=new View(this);
barre.setBackgroundColor(Color.argb(200,255,255,255));
int h=dp(6)+r.nextInt(dp(16));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(3),h);
p.setMargins(dp(1),0,dp(1),0);
ondes.addView(barre,p);
}
row.addView(ondes,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f));
TextView duree=new TextView(this);
duree.setText(dureeMs>0?formatTemps(dureeMs):"--:--");
duree.setTextColor(Color.WHITE);
duree.setTextSize(12);
duree.setPadding(dp(6),0,0,0);
row.addView(duree);
TextView vit=new TextView(this);
vit.setText(vitesseAudio(msgId)+"x");
vit.setTextColor(Color.WHITE);
vit.setTextSize(12);
vit.setGravity(Gravity.CENTER);
vit.setPadding(dp(8),dp(4),dp(8),dp(4));
GradientDrawable vg=new GradientDrawable();
vg.setCornerRadius(dp(10));
vg.setColor(Color.rgb(70,50,130));
vit.setBackground(vg);
vit.setOnClickListener(v->{cycleVitesse(msgId);vit.setText(vitesseAudio(msgId)+"x");});
LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-2,-2);
vp.setMargins(dp(6),0,0,0);
row.addView(vit,vp);
return row;
}
private void basculerAudio(String msgId,String encoded,TextView btn){
if(encoded==null||encoded.isEmpty()){toast("Message vocal indisponible.");return;}
if(msgId.equals(idLecture)&&lecteurAudio!=null){
try{
if(lecteurAudio.isPlaying()){
lecteurAudio.pause();
audioEnPause=true;
btn.setText("▶");
}else{
lecteurAudio.start();
audioEnPause=false;
btn.setText("⏸");
}
}catch(Exception e){toast("Lecture impossible.");}
return;
}
arreterLecture();
idLecture=msgId;
audioEnPause=false;
btn.setText("⏸");
mediaExecutor.execute(()->{
File temp=null;
try{
byte[] bytes=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
temp=new File(getCacheDir(),"play_"+msgId+".m4a");
try(OutputStream out=new FileOutputStream(temp)){out.write(bytes);}
final File fichier=temp;
runOnUiThread(()->demarrerLecture(fichier));
}catch(Exception e){
if(temp!=null)temp.delete();
runOnUiThread(()->{toast("Lecture audio impossible.");arreterLecture();});
}
});
}
private void demarrerLecture(File fichier){
if(!activityActive()){fichier.delete();return;}
try{
MediaPlayer mp=new MediaPlayer();
lecteurAudio=mp;
lecteurFichier=fichier;
mp.setDataSource(fichier.getAbsolutePath());
mp.setOnPreparedListener(p->{try{p.setPlaybackParams(p.getPlaybackParams().setSpeed(vitesseAudioValeur(idLecture)));}catch(Exception ignored){}p.start();});
mp.setOnCompletionListener(x->arreterLecture());
mp.setOnErrorListener((x,w,k)->{arreterLecture();toast("Lecture audio impossible.");return true;});
mp.prepareAsync();
}catch(Exception e){arreterLecture();toast("Lecture audio impossible.");}
}
private void arreterLecture(){
if(lecteurAudio!=null){try{lecteurAudio.release();}catch(Exception ignored){}lecteurAudio=null;}
if(lecteurFichier!=null){try{lecteurFichier.delete();}catch(Exception ignored){}lecteurFichier=null;}
idLecture=null;
audioEnPause=false;
if(activityActive())afficherMessagesCombines();
}
private void lireAudio(String encoded){
if(encoded==null||encoded.isEmpty()){toast("Message vocal indisponible.");return;}
arreterLecture();
try{mediaExecutor.execute(()->{
File temp=null;
try{
byte[] bytes=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
temp=new File(getCacheDir(),"play_audio_"+System.currentTimeMillis()+".m4a");
try(OutputStream out=new FileOutputStream(temp)){out.write(bytes);}
final File fichier=temp;
runOnUiThread(()->demarrerLecture(fichier));
}catch(Exception e){
if(temp!=null)temp.delete();
toast("Lecture audio impossible.");
}
});}catch(Exception e){toast("Service audio indisponible.");}
}
/*@Override
protected void onResume(){
afficherBarreAppel();
afficherBarreAppel();
afficherBarreAppel();
super.onResume();
ui=new WeakReference<>(this);
premierPlan=true;
marquerRecusCommeVus();
rafraichirBulleUpload();
traiterFile(getApplicationContext());
}
@Override
protected void onPause(){
premierPlan=false;
super.onPause();
}*/
@Override
protected void onResume(){
afficherBarreAppel();
afficherBarreAppel();
afficherBarreAppel();
super.onResume();
ui=new WeakReference<>(this);
premierPlan=true;
Presence.demarrer(senderUid);
annulerNotificationsChat();
marquerRecusCommeVus();
rafraichirBulleUpload();
traiterFile(getApplicationContext());
}
@Override
protected void onPause(){
premierPlan=false;
Presence.arreter(senderUid);
sauverBrouillon();
super.onPause();
}
@Override
protected void onDestroy(){
if(sentMessagesListener!=null)sentMessagesListener.remove();
if(receivedMessagesListener!=null)receivedMessagesListener.remove();
uploadHandler().removeCallbacks(recordTimeoutRunnable);
if(isRecording)annulerEnregistrement();else libererMediaRecorder();
arreterLecture();
WeakReference<ChatActivity> r=ui;
if(r!=null&&r.get()==this)ui=null;
try{notificationExecutor.shutdown();}catch(Exception ignored){}
try{mediaExecutor.shutdown();}catch(Exception ignored){}
if(saisieListener!=null)saisieListener.remove();
if(demandeListener!=null)demandeListener.remove();
if(amiListener!=null)amiListener.remove();
MAIN.removeCallbacks(rafraichirStatutRunnable);
if(statutListener!=null)statutListener.remove();
super.onDestroy();
}
private void ajouterReponsesRapides(){
if(etMessage==null)return;
ViewGroup barre=(ViewGroup)etMessage.getParent();
if(barre==null||!(barre.getParent() instanceof ViewGroup))return;
ViewGroup parentBarre=(ViewGroup)barre.getParent();
LinearLayout rangee=new LinearLayout(this);
rangee.setOrientation(LinearLayout.HORIZONTAL);
rangee.setPadding(dp(8),dp(4),dp(8),dp(4));
String[] mots={"👍","Ok","Merci"};
for(final String mot:mots){
TextView b=new TextView(this);
b.setText(mot);
b.setTextColor(Color.WHITE);
b.setTextSize(14);
b.setGravity(Gravity.CENTER);
b.setPadding(dp(14),dp(6),dp(14),dp(6));
GradientDrawable g=new GradientDrawable();
g.setCornerRadius(dp(16));
g.setColor(Color.rgb(40,50,70));
b.setBackground(g);
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
lp.setMargins(0,0,dp(8),0);
b.setOnClickListener(v->{
if(etMessage!=null){etMessage.setText(mot);envoyerMessage();}
});
rangee.addView(b,lp);
}
int idx=parentBarre.indexOfChild(barre);
parentBarre.addView(rangee,Math.max(0,idx),new LinearLayout.LayoutParams(-1,-2));
}
private final java.util.Map<String,Float> vitesses=new java.util.HashMap<>();
private float vitesseAudioValeur(String id){
Float v=vitesses.get(id);
return v==null?1f:v;
}
private String vitesseAudio(String id){
float v=vitesseAudioValeur(id);
return v==1f?"1":(v==1.5f?"1,5":"2");
}
private void cycleVitesse(String id){
float v=vitesseAudioValeur(id);
float n=v==1f?1.5f:(v==1.5f?2f:1f);
vitesses.put(id,n);
if(id.equals(idLecture)&&lecteurAudio!=null){
try{lecteurAudio.setPlaybackParams(lecteurAudio.getPlaybackParams().setSpeed(n));}catch(Exception ignored){}
}
}
private LinearLayout listeMentions;
private void verifierMention(){
if(etMessage==null)return;
String t=etMessage.getText().toString();
int at=t.lastIndexOf('@');
if(at<0||(at>0&&!Character.isWhitespace(t.charAt(at-1)))){masquerMentions();return;}
String filtre=t.substring(at+1);
if(filtre.contains(" ")){masquerMentions();return;}
afficherMentions(filtre.toLowerCase(java.util.Locale.ROOT),at);
}
private void masquerMentions(){
if(listeMentions!=null)listeMentions.setVisibility(View.GONE);
}
private void afficherMentions(final String filtre,final int debut){
if(listeMentions==null){
listeMentions=new LinearLayout(this);
listeMentions.setOrientation(LinearLayout.VERTICAL);
listeMentions.setBackgroundColor(Color.rgb(22,28,42));
listeMentions.setPadding(dp(8),dp(6),dp(8),dp(6));
ViewGroup barre=(ViewGroup)etMessage.getParent();
ViewGroup parent=(ViewGroup)barre.getParent();
parent.addView(listeMentions,parent.indexOfChild(barre),new LinearLayout.LayoutParams(-1,-2));
}
listeMentions.removeAllViews();
listeMentions.setVisibility(View.VISIBLE);
firestore.collection("friend_requests").whereEqualTo("from",senderUid).whereEqualTo("status","accepted").get().addOnSuccessListener(s->{
for(DocumentSnapshot d:s.getDocuments()){
final String uid=d.getString("to");
if(uid==null)continue;
ajouterMention(uid,filtre,debut);
}
});
firestore.collection("friend_requests").whereEqualTo("to",senderUid).whereEqualTo("status","accepted").get().addOnSuccessListener(s->{
for(DocumentSnapshot d:s.getDocuments()){
final String uid=d.getString("from");
if(uid==null)continue;
ajouterMention(uid,filtre,debut);
}
});
}
private void ajouterMention(final String uid,final String filtre,final int debut){
firestore.collection("users").document(uid).get().addOnSuccessListener(u->{
String pseudo=u.getString("pseudo");
if(pseudo==null||!pseudo.toLowerCase(java.util.Locale.ROOT).contains(filtre))return;
TextView t=new TextView(this);
t.setText("@"+pseudo);
t.setTextColor(Color.WHITE);
t.setTextSize(15);
t.setPadding(dp(10),dp(8),dp(10),dp(8));
t.setOnClickListener(v->{
String txt=etMessage.getText().toString();
String apres=txt.substring(Math.min(txt.length(),debut));
String nouveau=txt.substring(0,debut)+"@"+pseudo+" ";
etMessage.setText(nouveau);
etMessage.setSelection(nouveau.length());
masquerMentions();
});
listeMentions.addView(t);
});
}
private void notifierMentions(final String messageId,final String texte){
if(texte==null||!texte.contains("@")||firestore==null)return;
java.util.regex.Matcher m=java.util.regex.Pattern.compile("@([A-Za-z0-9_]{3,30})").matcher(texte);
final java.util.Set<String> pseudos=new java.util.HashSet<>();
while(m.find())pseudos.add(m.group(1).toLowerCase(java.util.Locale.ROOT));
if(pseudos.isEmpty())return;
firestore.collection("users").get().addOnSuccessListener(s->{
final java.util.List<String> uids=new java.util.ArrayList<>();
for(DocumentSnapshot d:s.getDocuments()){
String p=d.getString("pseudo");
if(p==null)continue;
if(pseudos.contains(p.toLowerCase(java.util.Locale.ROOT))&&!d.getId().equals(senderUid)&&!d.getId().equals(receiverUid))uids.add(d.getId());
}
if(uids.isEmpty())return;
new Thread(()->appelerNotifMention(messageId,uids)).start();
});
}
private void appelerNotifMention(String messageId,java.util.List<String> uids){
try{
com.google.firebase.auth.FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
if(u==null)return;
String token=com.google.android.gms.tasks.Tasks.await(u.getIdToken(false)).getToken();
org.json.JSONObject body=new org.json.JSONObject();
body.put("messageId",messageId);
body.put("mentions",new org.json.JSONArray(uids));
java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://tchadlychat-server.onrender.com/notify-mention").openConnection();
c.setRequestMethod("POST");
c.setConnectTimeout(15000);
c.setReadTimeout(30000);
c.setDoOutput(true);
c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
c.setRequestProperty("Authorization","Bearer "+token);
byte[] b=body.toString().getBytes("UTF-8");
c.setFixedLengthStreamingMode(b.length);
try(java.io.OutputStream o=c.getOutputStream()){o.write(b);}
c.getResponseCode();
c.disconnect();
}catch(Exception ignored){}
}
private void appliquerIcone(int res){
btnEnvoyer.setText("");
btnEnvoyer.setCompoundDrawablesWithIntrinsicBounds(res,0,0,0);
btnEnvoyer.setGravity(android.view.Gravity.CENTER);
btnEnvoyer.setPadding(0,0,0,0);
}
private void afficherBarreAppel(){
CallOverlay.cacher();
if(layoutMessages==null||!(layoutMessages.getParent() instanceof android.view.ViewGroup))return;
android.view.ViewGroup p=(android.view.ViewGroup)layoutMessages.getParent();
android.view.View vieille=p.findViewWithTag("barre_appel");
if(vieille!=null)p.removeView(vieille);
if(!CallService.actif())return;
android.widget.TextView barre=new android.widget.TextView(this);
barre.setTag("barre_appel");
barre.setText("📞 Appel en cours · touche pour revenir");
barre.setTextColor(android.graphics.Color.WHITE);
barre.setBackgroundColor(android.graphics.Color.rgb(40,180,95));
barre.setGravity(android.view.Gravity.CENTER);
barre.setPadding(dp(10),dp(8),dp(10),dp(8));
barre.setOnClickListener(v->startActivity(CallService.intentRetour(this)));
p.addView(barre,0);
}
@Override
protected void onUserLeaveHint(){
super.onUserLeaveHint();
CallService.siQuitteApp(this);
}
private void afficherBarreAppel(){
CallOverlay.cacher();
if(layoutMessages==null||!(layoutMessages.getParent() instanceof android.view.ViewGroup))return;
android.view.ViewGroup p=(android.view.ViewGroup)layoutMessages.getParent();
android.view.View vieille=p.findViewWithTag("barre_appel");
if(vieille!=null)p.removeView(vieille);
if(!CallService.actif())return;
android.widget.TextView barre=new android.widget.TextView(this);
barre.setTag("barre_appel");
barre.setText("📞 Appel en cours · touche pour revenir");
barre.setTextColor(android.graphics.Color.WHITE);
barre.setBackgroundColor(android.graphics.Color.rgb(40,180,95));
barre.setGravity(android.view.Gravity.CENTER);
barre.setPadding(dp(10),dp(8),dp(10),dp(8));
barre.setOnClickListener(v->startActivity(CallService.intentRetour(this)));
p.addView(barre,0);
}
@Override
protected void onUserLeaveHint(){
super.onUserLeaveHint();
CallService.siQuitteApp(this);
}
private void afficherBarreAppel(){
CallOverlay.cacher();
if(layoutMessages==null||!(layoutMessages.getParent() instanceof android.view.ViewGroup))return;
android.view.ViewGroup p=(android.view.ViewGroup)layoutMessages.getParent();
android.view.View vieille=p.findViewWithTag("barre_appel");
if(vieille!=null)p.removeView(vieille);
if(!CallService.actif())return;
android.widget.TextView barre=new android.widget.TextView(this);
barre.setTag("barre_appel");
barre.setText("📞 Appel en cours · touche pour revenir");
barre.setTextColor(android.graphics.Color.WHITE);
barre.setBackgroundColor(android.graphics.Color.rgb(40,180,95));
barre.setGravity(android.view.Gravity.CENTER);
barre.setPadding(dp(10),dp(8),dp(10),dp(8));
barre.setOnClickListener(v->startActivity(CallService.intentRetour(this)));
p.addView(barre,0);
}
@Override
protected void onUserLeaveHint(){
super.onUserLeaveHint();
CallService.siQuitteApp(this);
}
}
