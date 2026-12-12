package com.chadrack.tchadlychat;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.app.Activity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
public class AideActivity extends Activity{
private static final String PREF="tchadly_aide",CLE="historique";
private static final int MAX=60;
private static final String[] SUGG={"Comment ajouter un ami ?","Comment changer le fond d'écran ?","Comment supprimer un message ?"};
private final Handler h=new Handler(Looper.getMainLooper());
private final List<JSONObject> msgs=new ArrayList<>();
private LinearLayout historiqueView,suggestionsView;
private ScrollView sv;
private EditText etQuestion;
private Button btnEnvoyer;
private boolean occupe=false;
@Override
protected void onCreate(Bundle b){
super.onCreate(b);
Theme.appliquerFond(this);
charger();
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setPadding(dp(16),dp(16),dp(16),dp(16));
LinearLayout haut=new LinearLayout(this);
haut.setOrientation(LinearLayout.HORIZONTAL);
haut.setGravity(Gravity.CENTER_VERTICAL);
TextView titre=new TextView(this);
titre.setText("Aide TchadlyChat");
titre.setTextColor(Color.WHITE);
titre.setTextSize(22);
titre.setTypeface(null,Typeface.BOLD);
haut.addView(titre,new LinearLayout.LayoutParams(0,-2,1f));
Button effacer=petitBouton("🗑 Effacer",Color.rgb(90,100,120));
effacer.setOnClickListener(v->{msgs.clear();sauver();rendre();});
haut.addView(effacer,new LinearLayout.LayoutParams(-2,dp(36)));
root.addView(haut);
TextView info=new TextView(this);
info.setText("Pose une question sur l'application. L'assistant ne lit pas tes messages privés. Appui long sur une de tes questions pour la modifier.");
info.setTextColor(Color.rgb(150,165,185));
info.setTextSize(13);
info.setPadding(0,dp(6),0,dp(10));
root.addView(info);
sv=new ScrollView(this);
historiqueView=new LinearLayout(this);
historiqueView.setOrientation(LinearLayout.VERTICAL);
sv.addView(historiqueView);
root.addView(sv,new LinearLayout.LayoutParams(-1,0,1f));
suggestionsView=new LinearLayout(this);
suggestionsView.setOrientation(LinearLayout.VERTICAL);
suggestionsView.setPadding(0,dp(8),0,dp(8));
for(String s:SUGG){
Button bs=petitBouton(s,Color.rgb(40,50,70));
bs.setOnClickListener(v->envoyer(s,false));
suggestionsView.addView(bs,new LinearLayout.LayoutParams(-1,dp(40)));
}
root.addView(suggestionsView);
LinearLayout bas=new LinearLayout(this);
bas.setOrientation(LinearLayout.HORIZONTAL);
bas.setGravity(Gravity.CENTER_VERTICAL);
etQuestion=new EditText(this);
etQuestion.setHint("Ta question…");
etQuestion.setHintTextColor(Color.rgb(120,135,160));
etQuestion.setTextColor(Color.WHITE);
etQuestion.setMaxLines(3);
bas.addView(etQuestion,new LinearLayout.LayoutParams(0,-2,1f));
btnEnvoyer=new Button(this);
btnEnvoyer.setText("Envoyer");
btnEnvoyer.setAllCaps(false);
btnEnvoyer.setTextColor(Color.WHITE);
btnEnvoyer.setBackgroundColor(Color.rgb(46,120,220));
btnEnvoyer.setOnClickListener(v->envoyer(etQuestion.getText().toString().trim(),false));
bas.addView(btnEnvoyer,new LinearLayout.LayoutParams(dp(110),dp(48)));
root.addView(bas);
setContentView(root);
rendre();
}
private void envoyer(final String q,boolean reessayer){
if(occupe||q==null||q.isEmpty())return;
if(reessayer&&msgs.size()>=2){msgs.remove(msgs.size()-1);msgs.remove(msgs.size()-1);}
final JSONArray hist=historiquePour();
ajouter("user",q);
etQuestion.setText("");
occupe=true;
btnEnvoyer.setEnabled(false);
rendre();
AiAide.demander(q,hist,new AiAide.Retour(){
@Override public void ok(final String r){h.post(()->{ajouter("assistant",r);fin();});}
@Override public void erreur(final String m){h.post(()->{Toast.makeText(AideActivity.this,m,Toast.LENGTH_SHORT).show();fin();});}
});
}
private void fin(){
occupe=false;
btnEnvoyer.setEnabled(true);
rendre();
}
private JSONArray historiquePour(){
JSONArray a=new JSONArray();
int debut=Math.max(0,msgs.size()-6);
for(int i=debut;i<msgs.size();i++)a.put(msgs.get(i));
return a;
}
private void ajouter(String role,String text){
try{msgs.add(new JSONObject().put("role",role).put("text",text));}catch(Exception ignored){}
while(msgs.size()>MAX)msgs.remove(0);
sauver();
}
private void charger(){
try{
JSONArray a=new JSONArray(getSharedPreferences(PREF,MODE_PRIVATE).getString(CLE,"[]"));
for(int i=0;i<a.length();i++)msgs.add(a.getJSONObject(i));
}catch(Exception ignored){}
}
private void sauver(){
JSONArray a=new JSONArray();
for(JSONObject o:msgs)a.put(o);
getSharedPreferences(PREF,MODE_PRIVATE).edit().putString(CLE,a.toString()).apply();
}
private void rendre(){
historiqueView.removeAllViews();
suggestionsView.setVisibility(msgs.isEmpty()?View.VISIBLE:View.GONE);
if(msgs.isEmpty()){
bulle("Bonjour ! Pose-moi une question sur TchadlyChat, ou choisis une suggestion.",false);
sv.post(()->sv.fullScroll(View.FOCUS_DOWN));
return;
}
for(int i=0;i<msgs.size();i++){
final JSONObject o=msgs.get(i);
final String role=o.optString("role");
final String text=o.optString("text");
final boolean estUser="user".equals(role);
final int index=i;
TextView t=bulle(text,estUser);
if(estUser){
t.setOnLongClickListener(v->{etQuestion.setText(text);etQuestion.setSelection(text.length());return true;});
}else{
t.setOnLongClickListener(v->{copier(text);return true;});
LinearLayout actions=new LinearLayout(this);
actions.setOrientation(LinearLayout.HORIZONTAL);
actions.setPadding(dp(4),0,0,dp(4));
Button pb=petitBouton("👎 Pas bonne",Color.rgb(70,50,50));
pb.setOnClickListener(v->signaler(index));
actions.addView(pb,new LinearLayout.LayoutParams(-2,dp(32)));
if(index==msgs.size()-1&&index>0){
Button rb=petitBouton("🔄 Autre réponse",Color.rgb(40,70,60));
rb.setOnClickListener(v->relancer());
LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-2,dp(32));
rp.setMargins(dp(6),0,0,0);
actions.addView(rb,rp);
}
historiqueView.addView(actions);
}
}
sv.post(()->sv.fullScroll(View.FOCUS_DOWN));
}
private TextView bulle(String t,boolean user){
TextView v=new TextView(this);
v.setText(t);
v.setTextColor(Color.WHITE);
v.setTextSize(15);
v.setPadding(dp(12),dp(8),dp(12),dp(8));
v.setBackgroundColor(user?Color.rgb(100,40,230):Color.rgb(40,44,56));
LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
p.gravity=user?Gravity.END:Gravity.START;
p.setMargins(0,dp(6),0,dp(2));
historiqueView.addView(v,p);
return v;
}
private void copier(String t){
ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
if(cm!=null){
cm.setPrimaryClip(ClipData.newPlainText("reponse",t));
Toast.makeText(this,"Copié.",Toast.LENGTH_SHORT).show();
}
}
private void signaler(int i){
String question="";
for(int j=i-1;j>=0;j--){
if("user".equals(msgs.get(j).optString("role"))){question=msgs.get(j).optString("text");break;}
}
AiAide.feedback(question,msgs.get(i).optString("text"));
Toast.makeText(this,"Merci, le retour est enregistré.",Toast.LENGTH_SHORT).show();
}
private void relancer(){
String q="";
for(int j=msgs.size()-1;j>=0;j--){
if("user".equals(msgs.get(j).optString("role"))){q=msgs.get(j).optString("text");break;}
}
envoyer(q,true);
}
private Button petitBouton(String t,int c){
Button b=new Button(this);
b.setText(t);
b.setAllCaps(false);
b.setTextSize(12);
b.setTextColor(Color.WHITE);
b.setBackgroundColor(c);
return b;
}
private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
}
