import { useEffect, useState } from "react";
import { Layout } from "@/components/Layout";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Table, TableBody, TableCell, TableHead, TableHeader, TableRow,
} from "@/components/ui/table";
import {
  Dialog, DialogContent, DialogHeader, DialogTitle, DialogFooter,
} from "@/components/ui/dialog";
import {
  AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent,
  AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Pencil, Trash2, Plus } from "lucide-react";
import { toast } from "sonner";
import { Cliente } from "@/types/cliente";
import {
  getClientesByEscritorioId, createCliente, updateCliente, deleteCliente,
} from "@/services/ClienteService";
import { getDono } from "@/services/donoService";

const emptyForm = { nome: "", email: "", senha: "", telefone: "", cpf: "" };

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

export default function DonoClientes() {
  const [clientes, setClientes] = useState<Cliente[]>([]);
  const [escritorioId, setEscritorioId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<Cliente | null>(null);
  const [editing, setEditing] = useState<Cliente | null>(null);
  const [form, setForm] = useState(emptyForm);
  const [saving, setSaving] = useState(false);
  const [formErrors, setFormErrors] = useState<Record<string, string>>({});

  const fetchData = async (eid: number) => {
    try {
      const data = await getClientesByEscritorioId(eid);
      setClientes(data);
    } catch {
      toast.error("Erro ao carregar clientes");
    }
  };

  useEffect(() => {
    const init = async () => {
      try {
        const dono = await getDono();
        if (!dono) { toast.error("Dono não encontrado"); return; }
        setEscritorioId(dono.escritorioId);
        await fetchData(dono.escritorioId);
      } finally {
        setLoading(false);
      }
    };
    init();
  }, []);

  const openNew = () => {
    setEditing(null);
    setForm(emptyForm);
    setFormErrors({});
    setDialogOpen(true);
  };

  const openEdit = (c: Cliente) => {
    setEditing(c);
    setForm({
      nome: c.nome,
      email: c.email,
      senha: "",
      telefone: formatTelefone(c.telefone ?? ""),
      cpf: formatCpf(c.cpf ?? ""),
    });
    setFormErrors({});
    setDialogOpen(true);
  };

  const setField = (field: keyof typeof emptyForm, value: string) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (formErrors[field]) setFormErrors((prev) => ({ ...prev, [field]: "" }));
  };

  const handleSave = async () => {
    if (!form.nome || !form.email || !form.cpf || (!editing && !form.senha)) {
      toast.error("Preencha os campos obrigatórios");
      return;
    }
    if (!escritorioId) return;
    setSaving(true);
    try {
      if (editing) {
        await updateCliente(editing.id, { nome: form.nome, email: form.email, telefone: form.telefone, cpf: form.cpf });
        toast.success("Cliente atualizado");
      } else {
        await createCliente({ nome: form.nome, email: form.email, senha: form.senha, telefone: form.telefone, cpf: form.cpf, escritorioId });
        toast.success("Cliente criado");
      }
      setDialogOpen(false);
      fetchData(escritorioId);
    } catch (err) {
      const data = (err as any)?.response?.data;
      if (data?.field) {
        setFormErrors({ [data.field]: data.error });
      } else if (data?.fields) {
        setFormErrors(data.fields);
      } else {
        toast.error("Erro ao salvar cliente");
      }
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget || !escritorioId) return;
    try {
      await deleteCliente(deleteTarget.id);
      toast.success("Cliente removido");
      setDeleteTarget(null);
      fetchData(escritorioId);
    } catch {
      toast.error("Erro ao remover cliente");
    }
  };

  return (
    <Layout>
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-3xl font-bold mb-1">Clientes</h1>
            <p className="text-muted-foreground">Gerencie os clientes do escritório</p>
          </div>
          <Button onClick={openNew}>
            <Plus size={16} className="mr-2" /> Novo Cliente
          </Button>
        </div>

        {loading ? (
          <p className="text-muted-foreground">Carregando...</p>
        ) : (
          <div className="rounded-md border">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Nome</TableHead>
                  <TableHead>E-mail</TableHead>
                  <TableHead>CPF</TableHead>
                  <TableHead>Telefone</TableHead>
                  <TableHead className="w-24">Ações</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {clientes.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} className="text-center text-muted-foreground py-8">
                      Nenhum cliente cadastrado
                    </TableCell>
                  </TableRow>
                ) : (
                  clientes.map((c) => (
                    <TableRow key={c.id}>
                      <TableCell className="font-medium">{c.nome}</TableCell>
                      <TableCell>{c.email}</TableCell>
                      <TableCell>{c.cpf}</TableCell>
                      <TableCell>{c.telefone}</TableCell>
                      <TableCell>
                        <div className="flex gap-1">
                          <Button variant="ghost" size="icon" onClick={() => openEdit(c)}>
                            <Pencil size={16} />
                          </Button>
                          <Button variant="ghost" size="icon" onClick={() => setDeleteTarget(c)}>
                            <Trash2 size={16} className="text-destructive" />
                          </Button>
                        </div>
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </div>
        )}
      </div>

      <Dialog open={dialogOpen} onOpenChange={(o) => { setDialogOpen(o); if (!o) setFormErrors({}); }}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editing ? "Editar Cliente" : "Novo Cliente"}</DialogTitle>
          </DialogHeader>
          <div className="space-y-4 py-2">
            <div className="space-y-1">
              <Label>Nome *</Label>
              <Input value={form.nome} onChange={(e) => setField("nome", e.target.value)} />
            </div>
            <div className="space-y-1">
              <Label>E-mail *</Label>
              <Input
                type="email"
                value={form.email}
                onChange={(e) => setField("email", e.target.value)}
                className={formErrors.email ? "border-destructive" : ""}
              />
              {formErrors.email && <p className="text-sm text-destructive">{formErrors.email}</p>}
            </div>
            {!editing && (
              <div className="space-y-1">
                <Label>Senha *</Label>
                <Input type="password" value={form.senha} onChange={(e) => setField("senha", e.target.value)} />
              </div>
            )}
            <div className="space-y-1">
              <Label>CPF *</Label>
              <Input
                value={form.cpf}
                onChange={(e) => setField("cpf", formatCpf(e.target.value))}
                placeholder="000.000.000-00"
                className={formErrors.cpf ? "border-destructive" : ""}
              />
              {formErrors.cpf && <p className="text-sm text-destructive">{formErrors.cpf}</p>}
            </div>
            <div className="space-y-1">
              <Label>Telefone</Label>
              <Input
                value={form.telefone}
                onChange={(e) => setField("telefone", formatTelefone(e.target.value))}
                placeholder="(11) 99999-9999"
                className={formErrors.telefone ? "border-destructive" : ""}
              />
              {formErrors.telefone && <p className="text-sm text-destructive">{formErrors.telefone}</p>}
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>Cancelar</Button>
            <Button onClick={handleSave} disabled={saving}>
              {saving ? "Salvando..." : "Salvar"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!deleteTarget} onOpenChange={(o) => !o && setDeleteTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Excluir cliente?</AlertDialogTitle>
            <AlertDialogDescription>
              O cliente "{deleteTarget?.nome}" será removido permanentemente.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancelar</AlertDialogCancel>
            <AlertDialogAction onClick={handleDelete} className="bg-destructive text-destructive-foreground hover:bg-destructive/90">
              Excluir
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Layout>
  );
}
