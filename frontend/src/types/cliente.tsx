export interface Cliente {
  id: number;
  usuarioId: number;
  escritorioId?: number;
  nome: string;
  email: string;
  telefone: string;
  cpf: string;
  ativo: boolean;
}
