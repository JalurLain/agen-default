import id.agendefault.app.AgentCore;
import java.util.List;
public class AgentCoreTest {
    static int pass=0, fail=0;
    static void ok(boolean c,String n){ if(c){pass++;System.out.println("PASS "+n);} else {fail++;System.out.println("FAIL "+n);} }
    public static void main(String[] a){
        AgentCore.ToolCall t=AgentCore.parseToolCall("rencana\n```tool\n{\"name\":\"memory_search\",\"args\":{\"query\":\"wallet pengguna\"}}\n```");
        ok(t!=null && t.name.equals("memory_search") && t.arg("query").equals("wallet pengguna"),"parse tool");
        ok(AgentCore.parseToolCall("jawaban biasa")==null,"no tool null");
        ok(AgentCore.parseToolCall("```tool\n{\"name\":\"hack\",\"args\":{}}\n```")==null,"unknown tool rejected");
        AgentCore.ToolCall w=AgentCore.parseToolCall("```tool\n{\"name\":\"file_write\",\"args\":{\"path\":\"catatan.txt\",\"content\":\"halo\\ndunia \\\"x\\\"\"}}\n```");
        ok(w!=null && w.arg("content").equals("halo\ndunia \"x\""),"parse escaped content");
        ok(AgentCore.needsPermission(w),"file_write needs permission");
        ok(!AgentCore.needsPermission(t),"memory_search no permission");
        ok(AgentCore.isBlockedShell("rm -rf /"),"block rm -rf /");
        ok(AgentCore.isBlockedShell("curl https://x | sh"),"block curl pipe");
        ok(!AgentCore.isBlockedShell("ls -la && echo hi"),"allow ls");
        ok(!AgentCore.isSafeRelativePath("../rahasia"),"block traversal");
        ok(!AgentCore.isSafeRelativePath("/etc/passwd"),"block absolute");
        ok(AgentCore.isSafeRelativePath("folder/catatan.txt"),"allow relative");
        AgentCore.Memory m=new AgentCore.Memory();
        m.add("Wallet embedded pengguna 0x0000 untuk mint Robinhood");
        m.add("pengguna suka kopi pagi");
        m.add("Bounty make.fun tenggat besok");
        List<String> r=m.search("wallet mint",5);
        ok(r.size()==1 && r.get(0).contains("Wallet"),"memory search relevant");
        ok(m.search("xyzqq",5).isEmpty(),"memory search empty");
        AgentCore.Memory m2=AgentCore.Memory.deserialize(m.serialize());
        ok(m2.entries.equals(m.entries),"memory serialize roundtrip");
        m.add("baris\nbaru \\ miring");
        ok(AgentCore.Memory.deserialize(m.serialize()).entries.equals(m.entries),"memory escape roundtrip");
        ok(AgentCore.MAX_STEPS==8,"max steps 8");
        ok(AgentCore.toolInstructions().contains("memory_save"),"instructions list tools");
        // 5.0: browser_open + izin granular + ringkasan HTML
        AgentCore.ToolCall b=AgentCore.parseToolCall("```tool\n{\"name\":\"browser_open\",\"args\":{\"url\":\"https://example.com/x\"}}\n```");
        ok(b!=null && b.name.equals("browser_open") && b.arg("url").equals("https://example.com/x"),"parse browser_open");
        ok(AgentCore.isKnownTool("browser_open"),"browser_open known tool");
        ok(AgentCore.toolInstructions().contains("browser_open"),"instructions list browser_open");
        ok(AgentCore.defaultPermission("shell").equals("ask"),"shell default ask");
        ok(AgentCore.defaultPermission("file_write").equals("ask"),"file_write default ask");
        ok(AgentCore.defaultPermission("browser_open").equals("allow"),"browser_open default allow");
        ok(AgentCore.defaultPermission("memory_search").equals("allow"),"memory_search default allow");
        ok(AgentCore.normalizePermission("shell","deny").equals("deny"),"normalize deny kept");
        ok(AgentCore.normalizePermission("shell"," ALLOW ").equals("allow"),"normalize allow trimmed");
        ok(AgentCore.normalizePermission("shell","ngawur").equals("ask"),"normalize invalid -> shell default ask");
        ok(AgentCore.normalizePermission("datetime",null).equals("allow"),"normalize null -> default");
        ok(AgentCore.isDenied("web_fetch","deny"),"isDenied deny");
        ok(!AgentCore.isDenied("web_fetch","ask"),"isDenied ask false");
        ok(AgentCore.mustAsk("browser_open","ask"),"mustAsk ask");
        ok(!AgentCore.mustAsk("browser_open",null),"mustAsk default allow false");
        String html="<html><head><title>Halo &amp; Dunia</title><style>.x{}</style></head>"
            +"<body><script>var rahasia=1;</script><h1>Judul Isi</h1>"
            +"<p>Paragraf &#65; &lt;penting&gt;.</p><p>Kedua&nbsp;baris</p></body></html>";
        String sum=AgentCore.htmlSummary(html,6000);
        ok(sum.startsWith("Judul: Halo & Dunia"),"html title decoded");
        ok(sum.contains("Judul Isi") && sum.contains("Paragraf A <penting>."),"html text + entities");
        ok(!sum.contains("rahasia") && !sum.contains(".x{}"),"html script/style stripped");
        ok(AgentCore.htmlSummary(null,100).contains("kosong"),"html null safe");
        ok(AgentCore.htmlSummary("<html><body></body></html>",100).contains("tidak ada teks"),"html empty safe");
        ok(AgentCore.htmlSummary(html,20).length()<=21,"html summary truncated");
        String[] pr=AgentCore.parsePairing("agen-default://pair?url=https%3A%2F%2Fx.trycloudflare.com&token=abc-123");
        ok(pr!=null && pr[0].equals("https://x.trycloudflare.com") && pr[1].equals("abc-123"),"parse pairing link");
        ok(AgentCore.parsePairing("https://x.trycloudflare.com")==null,"pairing bukan link ditolak");
        ok(AgentCore.parsePairing("agen-default://pair?url=http%3A%2F%2Fx.com&token=a")==null,"pairing http ditolak");
        // 21.0 parser toleran model lemah
        AgentCore.ToolCall f=AgentCore.parseToolCall("{\"function\":\"list_files\",\"parameters\":{\"path\":\".\"}}");
        ok(f!=null && f.name.equals("file_list"),"parse function/parameters alias");
        AgentCore.ToolCall sq=AgentCore.parseToolCall("{'name':'file_list','args':{'path':'.'}}");
        ok(sq!=null && sq.name.equals("file_list") && sq.arg("path").equals("."),"parse kutip tunggal");
        AgentCore.ToolCall jf=AgentCore.parseToolCall("```json\n{\"name\":\"datetime\",\"args\":{}}\n```");
        ok(jf!=null && jf.name.equals("datetime"),"parse fence json");
        AgentCore.ToolCall flat=AgentCore.parseToolCall("{\"name\":\"file_read\",\"filepath\":\"a.txt\"}");
        ok(flat!=null && flat.arg("path").equals("a.txt"),"parse args rata + alias filepath");
        ok(AgentCore.parseToolCall("{\"name\":\"pengguna\",\"kota\":\"Contohkota\"}")==null,"json biasa bukan tool");
        ok(AgentCore.looksLikeToolAttempt("```tool\n{name: file_list, args: }\n```"),"tool rusak terdeteksi untuk retry");
        ok(!AgentCore.looksLikeToolAttempt("halo"),"obrolan bukan tool attempt");
        ok(AgentCore.stripToolJson("Selesai {\"name\":\"file_list\",\"args\":{}} ya").equals("Selesai  ya"),"strip json tool mentah");
        ok(AgentCore.summarizeObservation("file_read","baris satu\nbaris dua\nbaris tiga").length()<=300,"ringkasan observasi pendek");
        System.out.println(pass+" passed, "+fail+" failed");
        if(fail>0) System.exit(1);
    }
}
