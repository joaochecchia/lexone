import { useEffect, useRef, useState } from "react";
import { Layout } from "@/components/Layout";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Card, CardContent } from "@/components/ui/card";
import { Separator } from "@/components/ui/separator";
import { toast } from "sonner";
import { Loader2, MailCheck, Smartphone, X } from "lucide-react";

type Canal2FA = 'email' | 'sms';
import { useAuth } from "@/contexts/AuthContext";
import { api } from "@/lib/api";
import { getCliente, updateMeuCliente } from "@/services/ClienteService";
import { getDono, updateMeuDono } from "@/services/donoService";
import { getAdvogado, updateMeuAdvogado } from "@/services/advogadoService";
import { getAdmin, updateMeuAdmin } from "@/services/adminService";

interface ProfileData {
  id: number;
  nome: string;
  email: string;
  telefone?: string;
  cpf?: string;
  oab?: string;
}

const roleLabel: Record<string, string> = {
  admin: "Administrador",
  dono: "Dono do Escritório",
  advogado: "Advogado",
  cliente: "Cliente",
};

const formatTelefone = (value: string) => {
  const digits = value.replace(/\D/g, "").slice(0, 11);
  if (!digits.length) return "";
  if (digits.length <= 2) return `(${digits}`;
  if (digits.length <= 7) return `(${digits.slice(0, 2)}) ${digits.slice(2)}`;
  return `(${digits.slice(0, 2)}) ${digits.slice(2, 7)}-${digits.slice(7)}`;
};

const formatCpf = (value: string) => {
  const digits = value.replace(/\D/g, "").slice(0, 11);
  if (digits.length <= 3) return digits;
  if (digits.length <= 6) return `${digits.slice(0, 3)}.${digits.slice(3)}`;
  if (digits.length <= 9) return `${digits.slice(0, 3)}.${digits.slice(3, 6)}.${digits.slice(6)}`;
  return `${digits.slice(0, 3)}.${digits.slice(3, 6)}.${digits.slice(6, 9)}-${digits.slice(9)}`;
};

function Initials({ nome }: { nome: string }) {
  const parts = nome.trim().split(" ");
  const initials = parts.length >= 2
    ? parts[0][0] + parts[parts.length - 1][0]
    : parts[0]?.slice(0, 2) ?? "??";
  return (
    <div className="w-20 h-20 rounded-full bg-primary/10 flex items-center justify-center text-primary text-2xl font-bold uppercase select-none">
      {initials}
    </div>
  );
}

export default function Perfil() {
  const { user, updateUser } = useAuth();
  const [data, setData] = useState<ProfileData | null>(null);
  const [form, setForm] = useState<ProfileData | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [formErrors, setFormErrors] = useState<Record<string, string>>({});

  const [show2FA, setShow2FA] = useState(false);
  const [etapa2FA, setEtapa2FA] = useState<'escolher' | 'verificar'>('escolher');
  const [codigo2FA, setCodigo2FA] = useState('');
  const [erro2FA, setErro2FA] = useState('');
  const [enviando2FA, setEnviando2FA] = useState(false);
  const [verificando2FA, setVerificando2FA] = useState(false);
  const [reenvioSegundos, setReenvioSegundos] = useState(0);
  const [canal2FA, setCanal2FA] = useState<Canal2FA>('email');
  const [contato2FA, setContato2FA] = useState('');
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    const load = async () => {
      try {
        let profile: ProfileData | null = null;

        if (user?.role === "cliente") {
          const c = await getCliente();
          if (c) profile = {
            id: c.id,
            nome: c.nome,
            email: c.email,
            telefone: formatTelefone(c.telefone ?? ""),
            cpf: formatCpf(c.cpf ?? ""),
          };
        } else if (user?.role === "dono") {
          const d = await getDono();
          if (d) profile = {
            id: d.id,
            nome: d.nome,
            email: d.email,
            telefone: formatTelefone(d.telefone ?? ""),
          };
        } else if (user?.role === "advogado") {
          const a = await getAdvogado();
          if (a) profile = {
            id: a.id,
            nome: a.nome,
            email: a.email,
            telefone: formatTelefone(a.telefone ?? ""),
            oab: a.oab,
          };
        } else if (user?.role === "admin") {
          const adm = await getAdmin();
          if (adm) profile = { id: adm.id, nome: adm.nome, email: adm.email };
        }

        setData(profile);
        setForm(profile);
      } catch {
        toast.error("Erro ao carregar perfil");
      } finally {
        setLoading(false);
      }
    };
    load();
  }, [user?.role]);

  const iniciarTimer = () => {
    setReenvioSegundos(60);
    clearInterval(timerRef.current!);
    timerRef.current = setInterval(() => {
      setReenvioSegundos(s => {
        if (s <= 1) { clearInterval(timerRef.current!); return 0; }
        return s - 1;
      });
    }, 1000);
  };

  const enviarCodigo2FA = async (canalAlvo: Canal2FA = canal2FA) => {
    if (!user?.email) return;
    setEnviando2FA(true);
    try {
      const { data: res } = await api.post('/auth/2fa/enviar', {
        email: user.email,
        proposito: 'alterar_dados',
        canal: canalAlvo,
      });
      if (res.contato) setContato2FA(res.contato);
      setEtapa2FA('verificar');
      iniciarTimer();
    } catch (err: any) {
      const msg = err?.response?.data?.error ?? 'Erro ao enviar código. Tente novamente.';
      toast.error(msg);
    } finally {
      setEnviando2FA(false);
    }
  };

  const abrirModal2FA = () => {
    if (!form || !data) return;
    if (!form.nome || !form.email) {
      toast.error("Nome e e-mail são obrigatórios");
      return;
    }
    setCodigo2FA('');
    setErro2FA('');
    setCanal2FA('email');
    setContato2FA('');
    setEtapa2FA('escolher');
    setShow2FA(true);
  };

  const confirmarSalvar = async () => {
    if (codigo2FA.length !== 6) { setErro2FA('Digite os 6 dígitos.'); return; }
    setVerificando2FA(true);
    setErro2FA('');
    try {
      await api.post('/auth/2fa/verificar', { email: user!.email, codigo: codigo2FA, proposito: 'alterar_dados' });
      setShow2FA(false);
      await executarSalvar();
    } catch (err: any) {
      setErro2FA(err?.response?.data?.error ?? 'Código inválido ou expirado.');
    } finally {
      setVerificando2FA(false);
    }
  };

  const executarSalvar = async () => {
    if (!form || !data) return;
    setSaving(true);
    try {
      if (user?.role === "cliente") {
        await updateMeuCliente({ nome: form.nome, email: form.email, telefone: form.telefone, cpf: form.cpf });
      } else if (user?.role === "dono") {
        await updateMeuDono({ nome: form.nome, email: form.email, telefone: form.telefone });
      } else if (user?.role === "advogado") {
        await updateMeuAdvogado({ nome: form.nome, email: form.email, oab: form.oab, telefone: form.telefone });
      } else if (user?.role === "admin") {
        await updateMeuAdmin({ nome: form.nome, email: form.email });
      }

      setData(form);
      setFormErrors({});
      updateUser({ nome: form.nome, email: form.email });
      toast.success("Perfil atualizado com sucesso");
    } catch (err) {
      const apiData = (err as any)?.response?.data;
      if (apiData?.field) {
        setFormErrors({ [apiData.field]: apiData.error });
      } else if (apiData?.fields) {
        setFormErrors(apiData.fields);
      } else {
        toast.error("Erro ao atualizar perfil");
      }
    } finally {
      setSaving(false);
    }
  };

  const set = (field: keyof ProfileData, value: string) => {
    setForm((prev) => prev ? { ...prev, [field]: value } : prev);
    if (formErrors[field]) setFormErrors((prev) => ({ ...prev, [field]: "" }));
  };

  return (
    <Layout>
      <div className="max-w-2xl mx-auto w-full space-y-8 px-4">

        <div>
          <h1 className="text-3xl font-bold">Meu Perfil</h1>
          <p className="text-muted-foreground mt-1">Gerencie suas informações pessoais</p>
        </div>

        {loading ? (
          <p className="text-muted-foreground">Carregando...</p>
        ) : !form ? (
          <p className="text-muted-foreground">Perfil não encontrado.</p>
        ) : (
          <Card>
            <CardContent className="p-8 space-y-8">

              <div className="flex items-center gap-5">
                <Initials nome={form.nome} />
                <div>
                  <p className="text-xl font-semibold">{data?.nome}</p>
                  <p className="text-sm text-muted-foreground">
                    {user?.role ? roleLabel[user.role] : ""}
                  </p>
                </div>
              </div>

              <Separator />

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">
                <div className="space-y-1">
                  <Label>Nome</Label>
                  <Input
                    value={form.nome}
                    onChange={(e) => set("nome", e.target.value)}
                    placeholder="Seu nome completo"
                  />
                </div>

                <div className="space-y-1">
                  <Label>E-mail</Label>
                  <Input
                    type="email"
                    value={form.email}
                    onChange={(e) => set("email", e.target.value)}
                    placeholder="seu@email.com"
                    className={formErrors.email ? "border-destructive" : ""}
                  />
                  {formErrors.email && <p className="text-sm text-destructive">{formErrors.email}</p>}
                </div>

                {form.telefone !== undefined && (
                  <div className="space-y-1">
                    <Label>Telefone</Label>
                    <Input
                      value={form.telefone ?? ""}
                      onChange={(e) => set("telefone", formatTelefone(e.target.value))}
                      placeholder="(11) 99999-9999"
                      className={formErrors.telefone ? "border-destructive" : ""}
                    />
                    {formErrors.telefone && <p className="text-sm text-destructive">{formErrors.telefone}</p>}
                  </div>
                )}

                {form.cpf !== undefined && (
                  <div className="space-y-1">
                    <Label>CPF</Label>
                    <Input
                      value={form.cpf ?? ""}
                      onChange={(e) => set("cpf", formatCpf(e.target.value))}
                      placeholder="000.000.000-00"
                      className={formErrors.cpf ? "border-destructive" : ""}
                    />
                    {formErrors.cpf && <p className="text-sm text-destructive">{formErrors.cpf}</p>}
                  </div>
                )}

                {form.oab !== undefined && (
                  <div className="space-y-1">
                    <Label>OAB</Label>
                    <Input
                      value={form.oab ?? ""}
                      onChange={(e) => set("oab", e.target.value)}
                      placeholder="SP123456"
                      className={formErrors.oab ? "border-destructive" : ""}
                    />
                    {formErrors.oab && <p className="text-sm text-destructive">{formErrors.oab}</p>}
                  </div>
                )}
              </div>

              <Separator />

              <div className="flex gap-3 justify-end">
                <Button variant="outline" onClick={() => { setForm(data); setFormErrors({}); }} disabled={saving}>
                  Cancelar
                </Button>
                <Button onClick={abrirModal2FA} disabled={saving || enviando2FA}>
                  {saving ? "Salvando..." : enviando2FA ? <><Loader2 size={14} className="animate-spin mr-2" />Enviando código...</> : "Salvar alterações"}
                </Button>
              </div>

              {show2FA && (
                <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4">
                  <Card className="w-full max-w-sm">
                    <CardContent className="p-6 space-y-4">

                      {/* Cabeçalho */}
                      <div className="flex items-start justify-between">
                        <p className="font-semibold">Confirmação de identidade</p>
                        <button onClick={() => setShow2FA(false)} className="text-muted-foreground hover:text-foreground">
                          <X size={18} />
                        </button>
                      </div>

                      {etapa2FA === 'escolher' ? (
                        /* ── Etapa 1: escolher canal ── */
                        <>
                          <p className="text-sm text-muted-foreground">
                            Como deseja receber o código de confirmação?
                          </p>

                          <button
                            type="button"
                            onClick={() => setCanal2FA('email')}
                            className={`w-full flex items-center gap-3 p-3 rounded-lg border-2 transition-colors text-left
                              ${canal2FA === 'email' ? 'border-primary bg-primary/5' : 'border-border hover:border-muted-foreground'}`}
                          >
                            <MailCheck size={18} className={canal2FA === 'email' ? 'text-primary' : 'text-muted-foreground'} />
                            <div>
                              <p className="text-sm font-medium">E-mail</p>
                              <p className="text-xs text-muted-foreground">{user?.email}</p>
                            </div>
                          </button>

                          <button
                            type="button"
                            onClick={() => setCanal2FA('sms')}
                            className={`w-full flex items-center gap-3 p-3 rounded-lg border-2 transition-colors text-left
                              ${canal2FA === 'sms' ? 'border-primary bg-primary/5' : 'border-border hover:border-muted-foreground'}`}
                          >
                            <Smartphone size={18} className={canal2FA === 'sms' ? 'text-primary' : 'text-muted-foreground'} />
                            <div>
                              <p className="text-sm font-medium">SMS</p>
                              <p className="text-xs text-muted-foreground">{form?.telefone || 'Telefone cadastrado'}</p>
                            </div>
                          </button>

                          <Button
                            className="w-full"
                            onClick={() => enviarCodigo2FA(canal2FA)}
                            disabled={enviando2FA}
                          >
                            {enviando2FA
                              ? <><Loader2 size={14} className="animate-spin mr-2" />Enviando...</>
                              : `Enviar código por ${canal2FA === 'sms' ? 'SMS' : 'E-mail'}`}
                          </Button>
                        </>
                      ) : (
                        /* ── Etapa 2: digitar código ── */
                        <>
                          <p className="text-sm text-muted-foreground">
                            Código enviado para <strong>{contato2FA}</strong>. Digite-o abaixo.
                          </p>
                          <Input
                            placeholder="000000"
                            value={codigo2FA}
                            onChange={e => { setCodigo2FA(e.target.value.replace(/\D/g, '').slice(0, 6)); setErro2FA(''); }}
                            className={`text-center text-xl tracking-widest font-mono ${erro2FA ? 'border-destructive' : ''}`}
                            maxLength={6}
                            autoFocus
                          />
                          {erro2FA && <p className="text-xs text-destructive">{erro2FA}</p>}
                          <Button className="w-full" onClick={confirmarSalvar} disabled={verificando2FA}>
                            {verificando2FA ? <><Loader2 size={14} className="animate-spin mr-2" />Verificando...</> : "Confirmar"}
                          </Button>
                          <div className="flex items-center justify-between text-xs text-muted-foreground">
                            <button
                              type="button"
                              onClick={() => { setEtapa2FA('escolher'); setCodigo2FA(''); setErro2FA(''); }}
                              className="hover:text-foreground transition-colors"
                            >
                              ← Trocar canal
                            </button>
                            {reenvioSegundos > 0
                              ? <span>Reenviar em <strong>{reenvioSegundos}s</strong></span>
                              : <button type="button" onClick={() => enviarCodigo2FA()} className="text-primary hover:underline">Reenviar código</button>
                            }
                          </div>
                        </>
                      )}

                    </CardContent>
                  </Card>
                </div>
              )}

            </CardContent>
          </Card>
        )}
      </div>
    </Layout>
  );
}
