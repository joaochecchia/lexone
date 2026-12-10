import { useRef, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { MailCheck, Smartphone, Loader2, ArrowLeft } from 'lucide-react';
import { toast } from 'sonner';
import { api } from '@/lib/api';
import { useAuth } from '@/contexts/AuthContext';

type Canal = 'email' | 'sms';
type Etapa = 'escolher' | 'verificar';

export default function VerificarEmail() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const { user } = useAuth();

  const email    = params.get('email') ?? user?.email ?? '';
  const redirect = params.get('redirect') ?? '/cliente/perfil';

  const [etapa, setEtapa] = useState<Etapa>('escolher');
  const [canal, setCanal] = useState<Canal>('email');
  const [contato, setContato] = useState('');
  const [enviando, setEnviando] = useState(false);

  const [codigo, setCodigo] = useState('');
  const [verificando, setVerificando] = useState(false);
  const [erro, setErro] = useState('');
  const [reenvioSegundos, setReenvioSegundos] = useState(0);
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  if (!email) { navigate('/login'); return null; }

  const iniciarTimer = () => {
    clearInterval(timerRef.current!);
    setReenvioSegundos(60);
    timerRef.current = setInterval(() => {
      setReenvioSegundos(s => {
        if (s <= 1) { clearInterval(timerRef.current!); return 0; }
        return s - 1;
      });
    }, 1000);
  };

  const enviarCodigo = async (canalAlvo: Canal) => {
    setEnviando(true);
    try {
      const { data } = await api.post('/auth/2fa/enviar', {
        email,
        proposito: 'cadastro',
        canal: canalAlvo,
      });
      if (data.contato) setContato(data.contato);
      setEtapa('verificar');
      iniciarTimer();
    } catch (err: any) {
      const msg = err?.response?.data?.error ?? 'Erro ao enviar código. Tente novamente.';
      toast.error(msg);
    } finally {
      setEnviando(false);
    }
  };

  const reenviar = async () => {
    if (reenvioSegundos > 0) return;
    setErro('');
    await enviarCodigo(canal);
    toast.success('Novo código enviado!');
  };

  const handleVerificar = async (e: React.FormEvent) => {
    e.preventDefault();
    if (codigo.length !== 6) { setErro('Digite os 6 dígitos do código.'); return; }
    setVerificando(true);
    setErro('');
    try {
      await api.post('/auth/2fa/verificar', { email, codigo, proposito: 'cadastro' });
      toast.success('Verificação concluída!');
      navigate(redirect);
    } catch (err: any) {
      setErro(err?.response?.data?.error ?? 'Código inválido ou expirado.');
    } finally {
      setVerificando(false);
    }
  };

  /* ── Etapa 1: escolher canal ── */
  if (etapa === 'escolher') {
    return (
      <div className="min-h-screen bg-gradient-subtle flex items-center justify-center p-4">
        <Card className="w-full max-w-md">
          <CardHeader className="text-center">
            <CardTitle className="text-2xl">Verificação de segurança</CardTitle>
            <p className="text-sm text-muted-foreground mt-1">
              Como deseja receber o código de verificação?
            </p>
          </CardHeader>
          <CardContent className="space-y-3">
            <button
              type="button"
              onClick={() => setCanal('email')}
              className={`w-full flex items-center gap-4 p-4 rounded-lg border-2 transition-colors text-left
                ${canal === 'email' ? 'border-primary bg-primary/5' : 'border-border hover:border-muted-foreground'}`}
            >
              <div className={`p-2 rounded-full ${canal === 'email' ? 'bg-primary/10' : 'bg-muted'}`}>
                <MailCheck size={22} className={canal === 'email' ? 'text-primary' : 'text-muted-foreground'} />
              </div>
              <div>
                <p className="font-medium">E-mail</p>
                <p className="text-xs text-muted-foreground">{email}</p>
              </div>
            </button>

            <button
              type="button"
              onClick={() => setCanal('sms')}
              className={`w-full flex items-center gap-4 p-4 rounded-lg border-2 transition-colors text-left
                ${canal === 'sms' ? 'border-primary bg-primary/5' : 'border-border hover:border-muted-foreground'}`}
            >
              <div className={`p-2 rounded-full ${canal === 'sms' ? 'bg-primary/10' : 'bg-muted'}`}>
                <Smartphone size={22} className={canal === 'sms' ? 'text-primary' : 'text-muted-foreground'} />
              </div>
              <div>
                <p className="font-medium">SMS</p>
                <p className="text-xs text-muted-foreground">Enviar para o telefone cadastrado</p>
              </div>
            </button>

            <Button
              className="w-full mt-2"
              onClick={() => enviarCodigo(canal)}
              disabled={enviando}
            >
              {enviando
                ? <><Loader2 size={16} className="animate-spin mr-2" />Enviando...</>
                : `Enviar código por ${canal === 'sms' ? 'SMS' : 'E-mail'}`}
            </Button>
          </CardContent>
        </Card>
      </div>
    );
  }

  /* ── Etapa 2: digitar código ── */
  return (
    <div className="min-h-screen bg-gradient-subtle flex items-center justify-center p-4">
      <Card className="w-full max-w-md">
        <CardHeader className="text-center">
          <div className="flex justify-center mb-2">
            {canal === 'sms'
              ? <Smartphone size={40} className="text-primary" />
              : <MailCheck size={40} className="text-primary" />
            }
          </div>
          <CardTitle className="text-2xl">Digite o código</CardTitle>
          <p className="text-sm text-muted-foreground mt-1">
            Código enviado para <strong>{contato || email}</strong>
          </p>
        </CardHeader>
        <CardContent className="space-y-4">
          <form onSubmit={handleVerificar} className="space-y-4">
            <div>
              <Input
                placeholder="000000"
                value={codigo}
                onChange={e => { setCodigo(e.target.value.replace(/\D/g, '').slice(0, 6)); setErro(''); }}
                className={`text-center text-2xl tracking-widest font-mono ${erro ? 'border-destructive' : ''}`}
                maxLength={6}
                autoFocus
              />
              {erro && <p className="text-xs text-destructive mt-1">{erro}</p>}
            </div>

            <Button type="submit" className="w-full" disabled={verificando}>
              {verificando
                ? <><Loader2 size={16} className="animate-spin mr-2" />Verificando...</>
                : 'Confirmar código'}
            </Button>
          </form>

          <div className="flex items-center justify-between text-sm text-muted-foreground">
            <button
              type="button"
              onClick={() => { setEtapa('escolher'); setCodigo(''); setErro(''); }}
              className="flex items-center gap-1 hover:text-foreground transition-colors"
            >
              <ArrowLeft size={14} /> Trocar canal
            </button>
            {reenvioSegundos > 0
              ? <span>Reenviar em <strong>{reenvioSegundos}s</strong></span>
              : <button type="button" onClick={reenviar} className="text-primary hover:underline font-medium">Reenviar código</button>
            }
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
