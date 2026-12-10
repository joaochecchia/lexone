import { useState } from 'react';
import { useLocation, Link } from 'react-router-dom';
import { api } from '@/lib/api';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { RadioGroup, RadioGroupItem } from '@/components/ui/radio-group';
import { ArrowLeft, Check, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { useAuth } from '@/contexts/AuthContext';

const plans = {
  Básico: { features: ['Chat jurídico ilimitado', 'Até 2 agendamentos/mês'] },
  Premium: { features: ['Tudo do Básico', 'Agendamentos ilimitados', 'Suporte 24/7'] },
  Empresarial: { features: ['Tudo do Premium', 'Múltiplos usuários', 'Advogado dedicado'] },
};

const formatPhone = (v: string) => {
  const d = v.replace(/\D/g, '').slice(0, 11);
  if (!d) return '';
  if (d.length <= 2) return `(${d}`;
  if (d.length <= 7) return `(${d.slice(0, 2)}) ${d.slice(2)}`;
  return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
};

const formatCpf = (v: string) => {
  const d = v.replace(/\D/g, '').slice(0, 11);
  if (d.length <= 3) return d;
  if (d.length <= 6) return `${d.slice(0, 3)}.${d.slice(3)}`;
  if (d.length <= 9) return `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6)}`;
  return `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6, 9)}-${d.slice(9)}`;
};

const validarCpf = (cpf: string): boolean => {
  const d = cpf.replace(/\D/g, '');
  if (d.length !== 11 || /^(\d)\1+$/.test(d)) return false;
  let sum = 0;
  for (let i = 0; i < 9; i++) sum += parseInt(d[i]) * (10 - i);
  let r = (sum * 10) % 11;
  if (r === 10 || r === 11) r = 0;
  if (r !== parseInt(d[9])) return false;
  sum = 0;
  for (let i = 0; i < 10; i++) sum += parseInt(d[i]) * (11 - i);
  r = (sum * 10) % 11;
  if (r === 10 || r === 11) r = 0;
  return r === parseInt(d[10]);
};

type FormFields = 'nome' | 'email' | 'telefone' | 'cpf' | 'senha' | 'confirmarSenha';
type FormState = Record<FormFields, string>;
type ErrorState = Record<FormFields, string>;

const validateField = (field: FormFields, value: string, senha?: string): string => {
  switch (field) {
    case 'nome':
      if (!value.trim()) return 'Nome obrigatório';
      if (value.trim().split(/\s+/).length < 2) return 'Informe o nome completo';
      return '';
    case 'email':
      if (!value.trim()) return 'E-mail obrigatório';
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) return 'E-mail inválido';
      return '';
    case 'telefone':
      if (!value.trim()) return 'Telefone obrigatório';
      if (value.replace(/\D/g, '').length < 10) return 'Telefone incompleto';
      return '';
    case 'cpf':
      if (!value.trim()) return 'CPF obrigatório';
      if (!validarCpf(value)) return 'CPF inválido';
      return '';
    case 'senha':
      if (!value) return 'Senha obrigatória';
      if (value.length < 8) return 'Mínimo 8 caracteres';
      return '';
    case 'confirmarSenha':
      if (!value) return 'Confirme a senha';
      if (value !== senha) return 'As senhas não coincidem';
      return '';
    default:
      return '';
  }
};

const FieldError = ({ msg }: { msg: string }) =>
  msg ? <p className="text-xs text-destructive mt-1">{msg}</p> : null;

export default function Checkout() {
  const location = useLocation();
  const { login } = useAuth();

  const [selectedPlan, setSelectedPlan] = useState<keyof typeof plans>(
    location.state?.selectedPlan || 'Premium'
  );
  const [form, setForm] = useState<FormState>({
    nome: '', email: '', telefone: '', cpf: '', senha: '', confirmarSenha: '',
  });

  const [errors, setErrors] = useState<ErrorState>({
    nome: '', email: '', telefone: '', cpf: '', senha: '', confirmarSenha: '',
  });

  const [touched, setTouched] = useState<Record<FormFields, boolean>>({
    nome: false, email: false, telefone: false, cpf: false, senha: false, confirmarSenha: false,
  });

  const [checking, setChecking] = useState<Partial<Record<FormFields, boolean>>>({});
  const [submitting, setSubmitting] = useState(false);

  const UNIQUE_MSGS: Record<string, string> = {
    nome: 'Este nome já está cadastrado',
    email: 'Este e-mail já está cadastrado',
    cpf: 'Este CPF já está cadastrado',
    telefone: 'Este número de celular já está cadastrado',
  };

  const checkAvailability = async (field: 'nome' | 'email' | 'cpf' | 'telefone', value: string): Promise<boolean> => {
    setChecking(c => ({ ...c, [field]: true }));
    try {
      const { data } = await api.get('/cadastro/verificar', { params: { campo: field, valor: value } });
      if (!data.disponivel) {
        setErrors(e => ({ ...e, [field]: UNIQUE_MSGS[field] }));
        return true;
      }
      return false;
    } catch {
      return false;
    } finally {
      setChecking(c => ({ ...c, [field]: false }));
    }
  };

  const plan = plans[selectedPlan];

  const set = (field: FormFields, value: string) => {
    setForm(prev => {
      const next = { ...prev, [field]: value };
      if (touched[field]) {
        const err = validateField(field, value, field === 'confirmarSenha' ? next.senha : undefined);
        setErrors(e => ({ ...e, [field]: err }));
        if (field === 'senha' && touched.confirmarSenha) {
          setErrors(e => ({ ...e, confirmarSenha: next.confirmarSenha !== value ? 'As senhas não coincidem' : '' }));
        }
      }
      return next;
    });
  };

  const handleBlur = async (field: FormFields) => {
    setTouched(t => ({ ...t, [field]: true }));
    const localError = validateField(field, form[field], field === 'confirmarSenha' ? form.senha : undefined);
    setErrors(e => ({ ...e, [field]: localError }));
    if (!localError && (field === 'nome' || field === 'email' || field === 'cpf' || field === 'telefone')) {
      await checkAvailability(field, form[field]);
    }
  };

  const inputClass = (field: FormFields) =>
    touched[field] && errors[field] ? 'border-destructive focus-visible:ring-destructive' : '';

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    const allTouched = Object.fromEntries(
      (Object.keys(form) as FormFields[]).map(k => [k, true])
    ) as Record<FormFields, boolean>;
    setTouched(allTouched);

    const newErrors = Object.fromEntries(
      (Object.keys(form) as FormFields[]).map(k => [
        k,
        validateField(k, form[k], k === 'confirmarSenha' ? form.senha : undefined),
      ])
    ) as ErrorState;
    setErrors(newErrors);

    if (Object.values(newErrors).some(Boolean)) return;

    setSubmitting(true);
    try {
      const [nomeErr, emailErr, cpfErr, telefoneErr] = await Promise.all([
        checkAvailability('nome', form.nome),
        checkAvailability('email', form.email),
        checkAvailability('cpf', form.cpf),
        checkAvailability('telefone', form.telefone),
      ]);
      if (nomeErr || emailErr || cpfErr || telefoneErr) return;
    } finally {
      setSubmitting(false);
    }

    const userData = {
      nome: form.nome, email: form.email, telefone: form.telefone,
      cpf: form.cpf, senha: form.senha,
    };

    setSubmitting(true);
    try {
      await api.post('/auth/register', {
        email: userData.email,
        nome: userData.nome,
        senhaHash: userData.senha,
        role: 'CLIENTE',
        ativo: true,
        clienteDTO: {
          cpf: userData.cpf,
          telefone: userData.telefone,
          escritorioId: location.state?.escritorioId ?? null,
        },
      });

      toast.success('Conta criada com sucesso!');
      await login(userData.email, userData.senha, '/cliente/chat');
    } catch (err: any) {
      const message =
        err?.response?.data?.fields?.email ||
        err?.response?.data?.fields?.cpf ||
        err?.response?.data?.fields?.telefone ||
        err?.response?.data?.error ||
        err?.response?.data?.Message ||
        'Erro ao criar conta';

      toast.error(message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-secondary py-8">
      <div className="container mx-auto px-4 max-w-6xl">
        <Link to="/" className="inline-flex items-center gap-2 text-primary hover:text-primary/80 mb-6">
          <ArrowLeft size={20} /> Voltar
        </Link>

        <div className="grid lg:grid-cols-3 gap-8">
          <div className="lg:col-span-2">
            <Card>
              <CardHeader>
                <CardTitle className="text-2xl">Criar Conta</CardTitle>
              </CardHeader>
              <CardContent>
                <form onSubmit={handleSubmit} className="space-y-6">

                  {/* Plano */}
                  <div className="space-y-4">
                    <Label className="text-lg">Escolha seu Plano</Label>
                    <RadioGroup value={selectedPlan} onValueChange={v => setSelectedPlan(v as keyof typeof plans)}>
                      {Object.entries(plans).map(([name, details]) => (
                        <div key={name} className="flex items-center space-x-3 border border-border rounded-lg p-4 hover:border-primary transition-colors">
                          <RadioGroupItem value={name} id={name} />
                          <Label htmlFor={name} className="flex-1 cursor-pointer">
                            <div className="font-semibold">{name}</div>
                            <div className="text-sm text-muted-foreground">
                              Acesso liberado sem cobrança
                            </div>
                          </Label>
                        </div>
                      ))}
                    </RadioGroup>
                  </div>

                  {/* Dados pessoais */}
                  <div className="space-y-4">
                    <Label className="text-lg">Dados Pessoais</Label>
                    <div className="grid sm:grid-cols-2 gap-4">
                      <div>
                        <Label htmlFor="nome">Nome Completo</Label>
                        <div className="relative">
                          <Input
                            id="nome"
                            value={form.nome}
                            onChange={e => set('nome', e.target.value)}
                            onBlur={() => handleBlur('nome')}
                            className={inputClass('nome')}
                            placeholder="João da Silva"
                          />
                          {checking.nome && <Loader2 size={14} className="absolute right-3 top-1/2 -translate-y-1/2 animate-spin text-muted-foreground" />}
                        </div>
                        <FieldError msg={touched.nome ? errors.nome : ''} />
                      </div>
                      <div>
                        <Label htmlFor="email">E-mail</Label>
                        <div className="relative">
                          <Input
                            id="email"
                            type="email"
                            value={form.email}
                            onChange={e => set('email', e.target.value)}
                            onBlur={() => handleBlur('email')}
                            className={inputClass('email')}
                            placeholder="voce@exemplo.com"
                          />
                          {checking.email && <Loader2 size={14} className="absolute right-3 top-1/2 -translate-y-1/2 animate-spin text-muted-foreground" />}
                        </div>
                        <FieldError msg={touched.email ? errors.email : ''} />
                      </div>
                      <div>
                        <Label htmlFor="telefone">Telefone</Label>
                        <div className="relative">
                          <Input
                            id="telefone"
                            value={form.telefone}
                            onChange={e => set('telefone', formatPhone(e.target.value))}
                            onBlur={() => handleBlur('telefone')}
                            className={inputClass('telefone')}
                            placeholder="(11) 99999-9999"
                          />
                          {checking.telefone && <Loader2 size={14} className="absolute right-3 top-1/2 -translate-y-1/2 animate-spin text-muted-foreground" />}
                        </div>
                        <FieldError msg={touched.telefone ? errors.telefone : ''} />
                      </div>
                      <div>
                        <Label htmlFor="cpf">CPF</Label>
                        <div className="relative">
                          <Input
                            id="cpf"
                            value={form.cpf}
                            onChange={e => set('cpf', formatCpf(e.target.value))}
                            onBlur={() => handleBlur('cpf')}
                            className={inputClass('cpf')}
                            placeholder="000.000.000-00"
                          />
                          {checking.cpf && <Loader2 size={14} className="absolute right-3 top-1/2 -translate-y-1/2 animate-spin text-muted-foreground" />}
                        </div>
                        <FieldError msg={touched.cpf ? errors.cpf : ''} />
                      </div>
                    </div>
                  </div>

                  {/* Senha */}
                  <div className="space-y-4">
                    <Label className="text-lg">Criar Senha de Acesso</Label>
                    <div className="grid sm:grid-cols-2 gap-4">
                      <div>
                        <Label htmlFor="senha">Senha</Label>
                        <Input
                          id="senha"
                          type="password"
                          value={form.senha}
                          onChange={e => set('senha', e.target.value)}
                          onBlur={() => handleBlur('senha')}
                          className={inputClass('senha')}
                          placeholder="Mínimo 8 caracteres"
                        />
                        <FieldError msg={touched.senha ? errors.senha : ''} />
                      </div>
                      <div>
                        <Label htmlFor="confirmarSenha">Confirmar Senha</Label>
                        <Input
                          id="confirmarSenha"
                          type="password"
                          value={form.confirmarSenha}
                          onChange={e => set('confirmarSenha', e.target.value)}
                          onBlur={() => handleBlur('confirmarSenha')}
                          className={inputClass('confirmarSenha')}
                          placeholder="Repita a senha"
                        />
                        <FieldError msg={touched.confirmarSenha ? errors.confirmarSenha : ''} />
                      </div>
                    </div>
                  </div>

                  <Button
                    type="submit"
                    size="lg"
                    className="w-full"
                    disabled={submitting || Object.values(checking).some(Boolean)}
                  >
                    {submitting
                      ? <><Loader2 size={16} className="animate-spin mr-2" />Criando conta...</>
                      : 'Criar conta'}
                  </Button>
                </form>
              </CardContent>
            </Card>
          </div>

          {/* Resumo */}
          <div className="lg:col-span-1">
            <Card className="sticky top-8">
              <CardHeader>
                <CardTitle>Resumo</CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div>
                  <div className="flex items-center gap-2 font-semibold mb-1">
                    {selectedPlan}
                  </div>
                  <ul className="space-y-2 text-sm">
                    {plan.features.map((f, i) => (
                      <li key={i} className="flex items-start gap-2">
                        <Check size={16} className="text-success mt-0.5 flex-shrink-0" />
                        <span>{f}</span>
                      </li>
                    ))}
                  </ul>
                </div>

                <div className="border-t pt-4 space-y-1">
                  <div className="flex justify-between font-bold text-lg">
                    <span>Acesso</span>
                    <span>Sem cobrança</span>
                  </div>
                </div>

                <div className="bg-accent/10 border border-accent/20 rounded-lg p-4 text-sm">
                  <p className="font-semibold mb-1">Precisa de ajuda?</p>
                  <a href="https://wa.me/5511999999999" target="_blank" rel="noopener noreferrer">
                    <Button variant="outline" size="sm" className="w-full mt-1">Falar no WhatsApp</Button>
                  </a>
                </div>
              </CardContent>
            </Card>
          </div>
        </div>
      </div>
    </div>
  );
}
