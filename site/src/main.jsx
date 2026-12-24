import React,{useEffect,useRef,useState} from 'react';
import {createRoot} from 'react-dom/client';
import {ArrowDown,ArrowUpRight,Download,Mic,ShieldCheck,ArrowDownLeft,Smartphone,CalendarDays,Plus,LockKeyhole} from 'lucide-react';
import '@fontsource-variable/dm-sans';
import '@fontsource-variable/fraunces';
import '@fontsource-variable/fraunces/wght-italic.css';
import './styles.css';
const Logo=()=> <a href="#inicio" className="logo" aria-label="Clareia, início"><img src="./folha.png" alt="" width="38" height="38"/>clareia.</a>;
const APK_URL='https://github.com/Lucasvdlk10/clareia/releases';
async function submitLead(fields){
  const params=new URLSearchParams(location.search);
  const payload={form_name:'clareia-download',source:'site-clareia',form_token:'405d4f86eaff7a757ebfb9eba978cf66b88bd4c6',fields:{...fields,website:fields.website||''},page_url:location.href,tracking:{utm_source:params.get('utm_source')||'',utm_medium:params.get('utm_medium')||'',utm_campaign:params.get('utm_campaign')||''},wrdab_website:fields.website||'',wrdab_elapsed_ms:String(Math.max(1000,Math.round(performance.now())))};
  const r=await fetch('https://leadshub.marketingcore.com.br/api/leads/ingest',{method:'POST',headers:{'Content-Type':'application/json',Accept:'application/json'},body:JSON.stringify(payload)});
  const result=await r.json().catch(()=>({}));
  if(!r.ok||result.success!==true)throw new Error(result.error||r.status);
}
function Apk({small=false}){
  const [open,setOpen]=useState(false);const [status,setStatus]=useState('idle');const [notice,setNotice]=useState('');
  const label=small?'Baixar APK':'Baixar para Android';
  let done=false;try{done=localStorage.getItem('clareia_lead_ok')==='1'}catch{}
  if(done&&!open)return <a className={small?'download small':'download'} href={APK_URL}><Download size={19}/>{label}</a>;
  async function submit(e){e.preventDefault();const form=e.currentTarget;if(!form.reportValidity())return;const d=Object.fromEntries(new FormData(form).entries());setStatus('loading');setNotice('');
    try{await submitLead({name:(d.name||'').trim(),phone:(d.phone||'').trim(),email:(d.email||'').trim(),website:d.website||'',app_version:'0.8.0-beta'});
      try{localStorage.setItem('clareia_lead_ok','1')}catch{}
      setStatus('success');setNotice('Recebido! Abrindo a página de download do APK…');window.open(APK_URL,'_blank','noopener');
    }catch{setStatus('error');setNotice('Não conseguimos registrar seus dados agora, então o download ainda não foi liberado. Confira a conexão e tente novamente — seus dados continuam preenchidos.')}}
  return <><button type="button" className={small?'download small':'download'} onClick={()=>setOpen(true)}><Download size={19}/>{label}</button>
  {open&&<div className="gate-backdrop" role="presentation" onClick={e=>{if(e.target===e.currentTarget)setOpen(false)}}><div className="gate" role="dialog" aria-modal="true" aria-labelledby="gate-title">
    <button type="button" className="gate-close" aria-label="Fechar" onClick={()=>setOpen(false)}>×</button>
    <h2 id="gate-title">Baixar o Clareia</h2><p>Deixe seu nome, telefone e e-mail para liberar o APK beta e receber avisos das próximas versões. Sem spam.</p>
    <form onSubmit={submit} aria-busy={status==='loading'}>
      <label>Nome *<input name="name" autoComplete="name" required minLength={2} placeholder="Seu nome"/></label>
      <label>Telefone / WhatsApp *<input name="phone" type="tel" autoComplete="tel" inputMode="tel" required minLength={10} placeholder="(31) 99999-9999"/></label>
      <label>E-mail *<input name="email" type="email" autoComplete="email" required placeholder="voce@email.com"/></label>
      <input name="website" tabIndex={-1} autoComplete="off" aria-hidden="true" style={{position:'absolute',left:'-9999px',width:1,height:1,opacity:0}}/>
      {status==='success'?<a className="download" href={APK_URL} target="_blank" rel="noopener"><Download size={19}/>Baixar APK agora</a>
      :<button className="download" type="submit" disabled={status==='loading'}><Download size={19}/>{status==='loading'?'Registrando…':status==='error'?'Tentar novamente e baixar':'Liberar download'}</button>}
      <p role={status==='error'?'alert':'status'} className={status==='error'?'gate-error':'gate-ok'}>{notice}</p>
    </form></div></div>}</>;
}
function Device(){
 const el=useRef(null);
 useEffect(()=>{let active=true,clear;const mq=matchMedia('(prefers-reduced-motion: reduce)');if(!mq.matches&&!navigator.connection?.saveData){import('./folhas.js').then(({plant})=>{if(active)clear=plant(el.current)}).catch(()=>{})}return()=>{active=false;clear?.()}},[]);
 return <figure><div ref={el} className="scene" aria-hidden="true"/><div className="phone"><img src="./painel.png" width="780" height="1688" fetchPriority="high" alt="Painel do Clareia com as receitas, as despesas e a próxima conta a pagar."/></div><div className="tag"><Mic size={23}/><div><small>Conversar</small><span>Gastei 35 no mercado.</span></div></div><figcaption>Tela do app com dados de exemplo</figcaption></figure>
}
const examples=[['Mercado','Gastei 35 no mercado.','Mercado','Saída','− R$ 35,00','Alimentação',ArrowUpRight],['Freela','Recebi 450 de freela.','Freela','Entrada','+ R$ 450,00','Serviços',ArrowDownLeft],['Conta de luz','Devo 90 de luz.','Luz','A pagar','R$ 90,00','Escolher vencimento',CalendarDays]];
function Demo(){const [index,set]=useState(0);const [,phrase,title,kind,value,category,Icon]=examples[index];return <section className="demo" id="exemplo"><div className="wrap pair"><div><small>Por voz ou texto</small><h2>Do jeito que<br/>você <em>fala.</em></h2><p>Você pode contar várias coisas de uma vez. O Clareia separa os valores e espera você conferir. Se ainda não pagou a conta, ela fica fora das despesas.</p><p>Escolha um exemplo:</p><div className="tabs">{examples.map(([name],i)=><button key={name} aria-pressed={i===index} onClick={()=>set(i)}>{name}</button>)}</div></div><div className="sample" aria-live="polite"><div className="quote"><Mic/>{phrase}</div><div className="dashes"/><div className="slip" key={title}><small>Para revisar</small><div className="item"><span><Icon/></span><div><strong>{title}</strong><br/>{category}</div></div><div className="amount"><span>{kind}</span><b>{value}</b></div></div></div></div></section>}
const questions=[['Preciso de uma conta Google?', 'Não. Abra o Clareia e faça o primeiro lançamento. Não há login, integração com a caixa de e-mail ou conexão com a sua conta bancária.'],['Meu celular precisa ter inteligência artificial?', 'Não. O lançamento manual e a separação de frases simples funcionam sem Gemini. O ditado requer Android 12 ou superior com reconhecimento local em português. Para interpretar relatos livres, o Clareia pode usar o Gemini Nano quando o modelo já está disponível no aparelho. Se ele não estiver, escreva uma frase como “paguei 25 no almoço”.'],['Como funcionam os avisos de compra e Pix?', 'A leitura vem desligada. Se quiser, ative nos ajustes do Clareia e autorize o acesso especial no Android. Essa permissão é ampla. O app filtra avisos de apps financeiros selecionados e só cria sugestões. A detecção pode falhar ou repetir uma compra. Confira os valores antes de salvar.'],['O que acontece se eu trocar de celular?', 'O histórico fica nesta instalação. Se desinstalar o app ou limpar os dados, você perde os registros. Antes de trocar de aparelho, guarde os lançamentos em JSON ou os extratos mensais em PDF. Os arquivos exportados são legíveis e não há importação automática.'],['Como instalar o APK?', 'Baixe o arquivo no Android 10 ou superior e abra-o em Downloads. Confira a origem e o nome Clareia. Se confiar no arquivo, permita a instalação por essa fonte e retire a permissão depois. Não desative as proteções do telefone. É uma versão beta independente: não importa os dados do app antigo.']];
export function App(){return <div id="inicio"><header className="wrap"><Logo/><nav><a href="#exemplo">Como funciona</a><a href="#privacidade">Privacidade</a><a href="#duvidas">Dúvidas</a></nav><Apk small/></header>
<main><section className="hero wrap"><div className="copy"><small><span className="dot"/>Finanças pessoais para Android</small><h1>Pra onde foi<br/>o <em>dinheiro?</em></h1><p>Conte o que gastou ou recebeu. O Clareia separa os valores para você conferir e mostra o que ainda falta pagar. Tudo no seu celular.</p><div className="buttons"><Apk/><a className="more" href="#exemplo">Ver exemplo <ArrowDown size={18}/></a></div><div className="note">Grátis · Android 10+ · APK beta 0.8.0</div></div><Device/></section>
<Demo/>
<section id="privacidade" className="wrap pair trust"><div><small><LockKeyhole size={17}/> Privacidade</small><h2>Seu histórico<br/>mora <em>aqui.</em></h2></div><div className="list"><div><Smartphone/><p><strong>No seu celular</strong>O banco de dados fica dentro do app. Dá para consultar os lançamentos até em modo avião.</p></div><div><ShieldCheck/><p><strong>Você libera o acesso</strong>Ative o bloqueio com a biometria ou o PIN do Android. Se preferir, deixe a leitura de notificações desligada.</p></div><div><Download/><p><strong>Uma cópia quando quiser</strong>Exporte um mês em PDF ou seus lançamentos em JSON. Escolha uma pasta privada para guardar o arquivo.</p></div></div></section>
<section id="duvidas" className="wrap pair faq"><h2>Antes de<br/><em>baixar.</em></h2><div>{questions.map(([q,a])=><details key={q}><summary>{q}<Plus size={20}/></summary><p>{a}</p></details>)}</div></section>
<section className="wrap end"><h2>Comece pelo <em>café de hoje.</em></h2><Apk/></section></main>
<footer className="wrap"><Logo/><span>© 2027 Clareia · Android · Versão beta<br/>🌿 Site desenvolvido com ❤️ por Marketing Core</span><a href="#inicio">Voltar ao topo ↑</a></footer></div>}
if(typeof document!=='undefined')createRoot(document.getElementById('root')).render(<App/>);