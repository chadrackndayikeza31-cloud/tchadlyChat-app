package com.chadrack.tchadlychat;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.UnderlineSpan;
import android.view.View;
import android.widget.TextView;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
public class Liens{
private static final Pattern URL=Pattern.compile("(https?://[^\\s]+|www\\.[^\\s]+)",Pattern.CASE_INSENSITIVE);
public static void appliquer(final Context c,TextView tv,String texte){
SpannableString s=new SpannableString(texte);
Matcher m=URL.matcher(texte);
while(m.find()){
final String brut=m.group();
final String cible=brut.toLowerCase().startsWith("www.")?"https://"+brut:brut;
s.setSpan(new ClickableSpan(){
@Override public void onClick(View v){
c.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(cible)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
}
@Override public void updateDrawState(android.text.TextPaint ds){
ds.setColor(Color.rgb(120,190,255));
ds.setUnderlineText(true);
}
},m.start(),m.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
}
tv.setText(s);
tv.setMovementMethod(LinkMovementMethod.getInstance());
}
}
