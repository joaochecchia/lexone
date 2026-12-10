import { useEffect, useRef, useState } from 'react';
import { useNavigate, useLocation, Link } from 'react-router-dom';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Copy, Check, Clock, AlertCircle, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { api } from '@/lib/api';
import { useAuth } from '@/contexts/AuthContext';
import { getPaymentErrorMessage, getPaymentResponseMessage } from '@/lib/paymentError';

interface LocationState {
  nome: string; email: string; telefone: string; cpf: string;
  senha: string; plano: string; ciclo: string; metodo: string;
  escritorioId?: number;
}

const newPaymentKey = () => {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2)}`;
};

export default function PaymentPix() {
  const navigate = useNavigate();
  const { login } = useAuth();
  const state = useLocation().state as LocationState | null;

  const [copied, setCopied] = useState(false);
  const [timeLeft, setTimeLeft] = useState(900);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [pixData, setPixData] = useState<{ chargeId: string; qrCode: string; qrCodeUrl: string } | null>(null);
  const [paymentStatus, setPaymentStatus] = useState<'pending' | 'paid' | 'failed'>('pending');
  const [failureMessage, setFailureMessage] = useState<string | null>(null);
  const idempotencyKeyRef = useRef(newPaymentKey());
  const pollingRef = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    if (!state?.email) { navigate('/checkout'); return; }

    api.post('/pagamento/pix', {
      nome: state.nome, email: state.email, telefone: state.telefone,
      cpf: state.cpf, senha: state.senha, plano: state.plano,
      ciclo: state.ciclo, metodo: 'pix', escritorioId: state.escritorioId ?? null,
      idempotencyKey: idempotencyKeyRef.current,
    })
      .then(({ data }) => {
        setPixData({ chargeId: data.chargeId, qrCode: data.pixQrCode, qrCodeUrl: data.pixQrCodeUrl });
      })
      .catch((err: unknown) => {
        const msg = getPaymentErrorMessage(err, 'Erro ao gerar PIX');
        setError(msg);
        toast.error(msg);
      })
      .finally(() => setLoading(false));
  }, []);

  // Countdown
  useEffect(() => {
    const t = setInterval(() => {
      setTimeLeft(p => {
        if (p <= 1) { clearInterval(t); toast.error('PIX expirado.'); navigate('/checkout'); return 0; }
        return p - 1;
      });
    }, 1000);
    return () => clearInterval(t);
  }, [navigate]);

  // Polling a cada 3s
  useEffect(() => {
    if (!pixData?.chargeId || paymentStatus !== 'pending') return;

    pollingRef.current = setInterval(async () => {
      try {
        const { data } = await api.get(`/pagamento/status/cobranca/${pixData.chargeId}`);
        if (data.status === 'paid') {
          clearInterval(pollingRef.current!);
          setPaymentStatus('paid');
          toast.success('Pagamento confirmado!');
          setTimeout(async () => {
            try { await login(state!.email, state!.senha, `/verificar-email?email=${encodeURIComponent(state!.email)}&redirect=/cliente/perfil`); }
            catch { toast.error('Conta criada! Faça login para continuar.'); navigate('/login'); }
          }, 1500);
        } else if (data.status === 'failed' || data.status === 'canceled') {
          clearInterval(pollingRef.current!);
          const msg = getPaymentResponseMessage(
            data,
            'PIX não confirmado. Gere um novo código ou tente outra forma de pagamento.'
          );
          setFailureMessage(msg);
          setPaymentStatus('failed');
          toast.error(msg);
        }
      } catch { /* ignora erros de rede no polling */ }
    }, 3000);

    return () => { if (pollingRef.current) clearInterval(pollingRef.current); };
  }, [pixData?.chargeId, paymentStatus]);

  const copyCode = () => {
    if (!pixData?.qrCode) return;
    navigator.clipboard.writeText(pixData.qrCode);
    setCopied(true);
    toast.success('Código copiado!');
    setTimeout(() => setCopied(false), 3000);
  };

  const minutes = Math.floor(timeLeft / 60);
  const seconds = timeLeft % 60;
  const amount = ({ Básico: 1, Premium: 1, Empresarial: 1 } as Record<string, number>)[state?.plano ?? 'Premium'] ?? 1;
  const amountAnual = ({ Básico: 1, Premium: 1, Empresarial: 1 } as Record<string, number>)[state?.plano ?? 'Premium'] ?? 1;
  const displayAmount = state?.ciclo === 'anual' ? amountAnual : amount;

  if (!state?.email) return null;

  return (
    <div className="min-h-screen bg-secondary py-8">
      <div className="container mx-auto px-4 max-w-2xl">
        <Card>
          <CardHeader className="text-center">
            <CardTitle className="text-2xl">Pagamento via PIX</CardTitle>
            <p className="text-muted-foreground mt-1">
              {state.plano} {state.ciclo === 'anual' ? 'Anual' : 'Mensal'} — R$ {displayAmount},00/mês
            </p>
          </CardHeader>
          <CardContent className="space-y-6">

            <div className="flex items-center justify-center gap-2 text-destructive">
              <Clock size={20} />
              <span className="font-semibold">
                Expira em: {minutes}:{seconds.toString().padStart(2, '0')}
              </span>
            </div>

            {loading && (
              <div className="flex flex-col items-center gap-3 py-10">
                <Loader2 size={48} className="animate-spin text-primary" />
                <p className="text-muted-foreground">Gerando QR Code...</p>
              </div>
            )}

            {error && (
              <div className="flex flex-col items-center gap-3 py-10 text-destructive">
                <AlertCircle size={48} />
                <p className="font-semibold">{error}</p>
                <Link to="/checkout"><Button variant="outline">Voltar ao checkout</Button></Link>
              </div>
            )}

            {!loading && !error && pixData && paymentStatus === 'pending' && (
              <>
                <div className="bg-white p-6 rounded-lg flex items-center justify-center">
                  {pixData.qrCodeUrl
                    ? <img src={pixData.qrCodeUrl} alt="QR Code PIX" className="w-48 h-48 object-contain" />
                    : <div className="w-48 h-48 bg-muted rounded flex items-center justify-center text-sm text-muted-foreground text-center p-4">Use o código abaixo</div>
                  }
                </div>

                <ol className="space-y-1 text-sm">
                  <li className="flex gap-2"><span className="font-bold">1.</span> Abra o app do seu banco</li>
                  <li className="flex gap-2"><span className="font-bold">2.</span> Escolha pagar via PIX</li>
                  <li className="flex gap-2"><span className="font-bold">3.</span> Escaneie o QR Code ou copie o código</li>
                </ol>

                <div className="space-y-2">
                  <p className="text-sm font-medium">Código PIX Copia e Cola</p>
                  <div className="flex gap-2">
                    <input value={pixData.qrCode} readOnly className="flex h-10 w-full rounded-md border border-input bg-background px-3 py-2 text-sm font-mono" />
                    <Button onClick={copyCode} variant="outline" size="icon" className="flex-shrink-0">
                      {copied ? <Check size={20} /> : <Copy size={20} />}
                    </Button>
                  </div>
                </div>

                <div className="bg-accent/10 border border-accent/20 rounded-lg p-4 text-sm text-center">
                  <div className="flex items-center justify-center gap-2 mb-1">
                    <Loader2 size={16} className="animate-spin" />
                    <span className="font-semibold">Aguardando pagamento...</span>
                  </div>
                  <p className="text-muted-foreground">Após confirmação, sua conta é criada automaticamente</p>
                </div>

                <Link to="/checkout">
                  <Button variant="outline" className="w-full">Voltar</Button>
                </Link>
              </>
            )}

            {paymentStatus === 'paid' && (
              <div className="flex flex-col items-center gap-3 py-10 text-success">
                <Check size={64} />
                <p className="text-xl font-bold">Pagamento confirmado!</p>
                <p className="text-muted-foreground">Redirecionando para seu perfil...</p>
              </div>
            )}

            {paymentStatus === 'failed' && (
              <div className="flex flex-col items-center gap-3 py-10 text-destructive">
                <AlertCircle size={48} />
                <p className="font-semibold">Pagamento não confirmado</p>
                {failureMessage && <p className="text-sm text-center">{failureMessage}</p>}
                <Link to="/checkout"><Button>Tentar novamente</Button></Link>
              </div>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
