import { useRef, useState } from 'react';
import { useNavigate, useLocation, Link } from 'react-router-dom';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Badge } from '@/components/ui/badge';
import { CreditCard, Smartphone, Lock, AlertCircle, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { api } from '@/lib/api';
import { useAuth } from '@/contexts/AuthContext';
import { getPaymentErrorMessage, getPaymentResponseMessage } from '@/lib/paymentError';

interface LocationState {
  nome: string; email: string; telefone: string; cpf: string;
  senha: string; plano: string; ciclo: string;
  metodo: 'credit_card' | 'debit_card';
  escritorioId?: number;
}

const prices: Record<string, Record<string, number>> = {
  Básico:      { mensal: 1, anual: 1 },
  Premium:     { mensal: 1, anual: 1 },
  Empresarial: { mensal: 1, anual: 1 },
};

const formatCardNumber = (v: string) => (v.replace(/\D/g, '').match(/.{1,4}/g)?.join(' ') || '').substring(0, 19);
const formatExpiry    = (v: string) => { const n = v.replace(/\D/g, ''); return n.length >= 2 ? `${n.slice(0, 2)}/${n.slice(2, 4)}` : n; };
const sleep = (ms: number) => new Promise(resolve => setTimeout(resolve, ms));
const newPaymentKey = () => {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2)}`;
};

const normalizedStatus = (status?: unknown) =>
  typeof status === 'string' ? status.toLowerCase() : '';

const isPendingStatus = (status?: unknown) => {
  const value = normalizedStatus(status);
  return !value || ['pending', 'processing', 'future'].includes(value);
};

const isFailureStatus = (status?: unknown) =>
  ['failed', 'canceled', 'cancelled', 'unpaid', 'past_due', 'chargedback'].includes(normalizedStatus(status));

export default function PaymentCreditCard() {
  const navigate = useNavigate();
  const { login } = useAuth();
  const state = useLocation().state as LocationState | null;

  const [processing, setProcessing] = useState(false);
  const [apiError, setApiError] = useState<string | null>(null);
  const [messageTone, setMessageTone] = useState<'error' | 'info'>('error');
  const [card, setCard] = useState({ number: '', name: '', expiry: '', cvv: '' });
  const [billing, setBilling] = useState({ zipCode: '', line1: '', city: '', state: '' });
  const [cepLoading, setCepLoading] = useState(false);
  const [cepError, setCepError] = useState('');
  const idempotencyKeyRef = useRef(newPaymentKey());
  const processingRef = useRef(false);

  if (!state?.email) { navigate('/checkout'); return null; }

  const isDebit = state.metodo === 'debit_card';
  const price = prices[state.plano]?.[state.ciclo] ?? 1;

  const setCardField = (f: keyof typeof card, v: string) => {
    if (!processingRef.current) idempotencyKeyRef.current = newPaymentKey();
    setCard(p => ({ ...p, [f]: v }));
  };

  const setBillingField = (f: keyof typeof billing, v: string) => {
    setBilling(p => ({ ...p, [f]: v }));
  };

  const fetchCep = async (raw: string) => {
    const digits = raw.replace(/\D/g, '');
    if (digits.length !== 8) return;
    setCepLoading(true);
    setCepError('');
    try {
      const res = await fetch(`https://viacep.com.br/ws/${digits}/json/`);
      const data = await res.json();
      if (data.erro) {
        setCepError('CEP não encontrado');
      } else {
        setBilling(p => ({
          ...p,
          line1: data.logradouro || p.line1,
          city: data.localidade || p.city,
          state: data.uf || p.state,
        }));
      }
    } catch {
      setCepError('Erro ao buscar CEP');
    } finally {
      setCepLoading(false);
    }
  };

  const waitForSubscriptionConfirmation = async (subscriptionId: string) => {
    const pendingFallback = 'Cartão verificado pelo banco. Aguardando confirmação da primeira cobrança pela Pagar.me.';

    for (let attempt = 0; attempt < 20; attempt += 1) {
      await sleep(3000);

      try {
        const { data } = await api.get(`/pagamento/status/assinatura/${subscriptionId}`);

        if (data.status === 'active') {
          toast.success('Pagamento confirmado! Criando sua conta...');
          await login(state.email, state.senha, `/verificar-email?email=${encodeURIComponent(state.email)}&redirect=/cliente/perfil`);
          return;
        }

        if (isFailureStatus(data.status)) {
          const msg = getPaymentResponseMessage(
            data,
            'Pagamento não aprovado. A cobrança foi recusada pela Pagar.me.'
          );
          setMessageTone('error');
          setApiError(msg);
          toast.error(msg);
          return;
        }

        const msg = getPaymentResponseMessage(data, pendingFallback);
        setMessageTone('info');
        setApiError(msg);
      } catch {
        setMessageTone('info');
        setApiError('Cartão verificado. Ainda estamos aguardando a confirmação da Pagar.me.');
      }
    }

    const msg = 'Cartão verificado, mas a cobrança ainda está em análise. Tente entrar novamente em instantes ou refaça o pagamento se não liberar.';
    setMessageTone('info');
    setApiError(msg);
    toast.info(msg);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (processingRef.current) return;
    processingRef.current = true;
    setProcessing(true);
    setApiError(null);
    setMessageTone('error');

    const [expMonth, expYear] = card.expiry.split('/');

    try {
      const endpoint = state.metodo === 'debit_card' ? '/pagamento/debito' : '/pagamento/cartao';
      const { data } = await api.post(endpoint, {
        nome: state.nome, email: state.email, telefone: state.telefone,
        cpf: state.cpf, senha: state.senha, plano: state.plano,
        ciclo: state.ciclo, metodo: state.metodo,
        escritorioId: state.escritorioId ?? null,
        cardNumber: card.number, cardHolderName: card.name,
        cardExpMonth: expMonth, cardExpYear: expYear ? `20${expYear}` : '',
        cardCvv: card.cvv,
        billingZipCode: billing.zipCode.replace(/\D/g, ''),
        billingLine1: billing.line1,
        billingCity: billing.city,
        billingState: billing.state,
        idempotencyKey: idempotencyKeyRef.current,
      });

      if (data.status === 'active') {
        toast.success('Assinatura ativada! Criando sua conta...');
        await login(state.email, state.senha, `/verificar-email?email=${encodeURIComponent(state.email)}&redirect=/cliente/perfil`);
      } else if (isPendingStatus(data.status) && data.subscriptionId) {
        const msg = getPaymentResponseMessage(
          data,
          'Cartão verificado pelo banco. Aguardando confirmação da primeira cobrança pela Pagar.me.'
        );
        setMessageTone('info');
        setApiError(msg);
        toast.info(msg);
        await waitForSubscriptionConfirmation(data.subscriptionId);
      } else {
        const msg = getPaymentResponseMessage(
          data,
          'Pagamento não aprovado. Verifique os dados do cartão e tente novamente.'
        );
        setApiError(msg);
        toast.error(msg);
      }
    } catch (err: unknown) {
      const msg = getPaymentErrorMessage(err, 'Erro ao processar pagamento.');
      setMessageTone('error');
      setApiError(msg);
      toast.error(msg);
    } finally {
      processingRef.current = false;
      setProcessing(false);
    }
  };

  return (
    <div className="min-h-screen bg-gradient-subtle flex items-center justify-center p-4">
      <Card className="w-full max-w-md">
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-2xl">
            {isDebit ? <Smartphone className="text-primary" /> : <CreditCard className="text-primary" />}
            {isDebit ? 'Cartão de Débito' : 'Cartão de Crédito'}
          </CardTitle>
          <div className="flex items-center gap-2 mt-1 text-sm text-muted-foreground">
            <span>{state.plano}</span>
            <Badge variant="outline">{state.ciclo === 'anual' ? 'Anual' : 'Mensal'}</Badge>
            <span>— R$ {price},00/mês</span>
          </div>
          <p className="text-xs text-muted-foreground mt-1">
            {isDebit
              ? 'Débito · Pagamento único — renovação manual a cada mês'
              : 'Crédito · Cobrança automática todo mês via pagar.me'}
          </p>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <Label htmlFor="cardNumber">Número do Cartão</Label>
              <Input id="cardNumber" placeholder="1234 5678 9012 3456"
                value={card.number} onChange={e => setCardField('number', formatCardNumber(e.target.value))}
                maxLength={19} required />
            </div>
            <div>
              <Label htmlFor="cardName">Nome no Cartão</Label>
              <Input id="cardName" placeholder="NOME COMO ESTÁ NO CARTÃO"
                value={card.name} onChange={e => setCardField('name', e.target.value.toUpperCase())} required />
            </div>
            <div className="grid grid-cols-2 gap-4">
              <div>
                <Label htmlFor="expiry">Validade</Label>
                <Input id="expiry" placeholder="MM/AA"
                  value={card.expiry} onChange={e => setCardField('expiry', formatExpiry(e.target.value))}
                  maxLength={5} required />
              </div>
              <div>
                <Label htmlFor="cvv">CVV</Label>
                <Input id="cvv" placeholder="123"
                  value={card.cvv} onChange={e => setCardField('cvv', e.target.value.replace(/\D/g, ''))}
                  maxLength={4} required />
              </div>
            </div>

            <div>
              <Label className="text-sm font-medium">Endereço de Cobrança</Label>
              <div className="grid grid-cols-2 gap-3 mt-2">
                <div>
                  <Label htmlFor="zipCode" className="text-xs">CEP</Label>
                  <div className="relative">
                    <Input id="zipCode" placeholder="00000-000"
                      value={billing.zipCode}
                      onChange={e => {
                        const formatted = e.target.value.replace(/\D/g, '').replace(/(\d{5})(\d)/, '$1-$2').slice(0, 9);
                        setBillingField('zipCode', formatted);
                        fetchCep(formatted);
                      }}
                      maxLength={9} required
                      className={cepError ? 'border-destructive' : ''} />
                    {cepLoading && (
                      <Loader2 size={14} className="absolute right-3 top-1/2 -translate-y-1/2 animate-spin text-muted-foreground" />
                    )}
                  </div>
                  {cepError && <p className="text-xs text-destructive mt-1">{cepError}</p>}
                </div>
                <div>
                  <Label htmlFor="billingState" className="text-xs">Estado (UF)</Label>
                  <Input id="billingState" placeholder="SP"
                    value={billing.state}
                    onChange={e => setBillingField('state', e.target.value.toUpperCase().slice(0, 2))}
                    maxLength={2} required />
                </div>
                <div className="col-span-2">
                  <Label htmlFor="billingLine1" className="text-xs">Rua e Número</Label>
                  <Input id="billingLine1" placeholder="Rua Exemplo, 123"
                    value={billing.line1}
                    onChange={e => setBillingField('line1', e.target.value)}
                    required />
                </div>
                <div className="col-span-2">
                  <Label htmlFor="billingCity" className="text-xs">Cidade</Label>
                  <Input id="billingCity" placeholder="São Paulo"
                    value={billing.city}
                    onChange={e => setBillingField('city', e.target.value)}
                    required />
                </div>
              </div>
            </div>

            {apiError && (
              <div className={`flex items-start gap-2 rounded-lg border p-3 text-sm ${
                messageTone === 'error'
                  ? 'bg-destructive/10 border-destructive/30 text-destructive'
                  : 'bg-primary/10 border-primary/30 text-primary'
              }`}>
                {messageTone === 'error'
                  ? <AlertCircle size={16} className="mt-0.5 flex-shrink-0" />
                  : <Loader2 size={16} className="mt-0.5 flex-shrink-0 animate-spin" />
                }
                <span>{apiError}</span>
              </div>
            )}

            <div className="bg-muted p-3 rounded-lg flex items-start gap-2">
              <Lock size={16} className="text-primary mt-0.5 flex-shrink-0" />
              <p className="text-xs text-muted-foreground">
                Dados processados com segurança via pagar.me. Não armazenamos dados do cartão.
              </p>
            </div>

            <Button type="submit" className="w-full" disabled={processing}>
              {processing ? 'Processando...' : 'Confirmar Assinatura'}
            </Button>

            <Link to="/checkout">
              <Button type="button" variant="outline" className="w-full" disabled={processing}>Voltar</Button>
            </Link>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
