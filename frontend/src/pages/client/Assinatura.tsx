import { Layout } from '@/components/Layout';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { CheckCircle, Shield } from 'lucide-react';

const currentPlan = {
  name: 'Premium',
  status: 'active',
};

export default function Assinatura() {
  return (
    <Layout>
      <div className="max-w-4xl mx-auto">
        <h1 className="text-3xl font-bold mb-6">Meu Acesso</h1>

        <div className="grid md:grid-cols-2 gap-6 mb-8">
          <Card>
            <CardHeader>
              <CardTitle>Plano Atual</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div>
                <div className="flex items-center justify-between mb-2">
                  <span className="text-2xl font-bold">{currentPlan.name}</span>
                  <Badge variant={currentPlan.status === 'active' ? 'default' : 'destructive'}>
                    {currentPlan.status === 'active' ? 'Ativo' : 'Inativo'}
                  </Badge>
                </div>
                <p className="text-3xl font-bold text-primary">
                  Sem cobrança
                </p>
              </div>

              <div className="space-y-2 text-sm">
                <div className="flex items-center gap-2">
                  <CheckCircle size={16} className="text-success" />
                  <span>Acesso liberado ao portal e ao chat jurídico.</span>
                </div>
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Pagamento</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="border border-border rounded-lg p-4 flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="p-2 bg-accent/10 rounded">
                    <Shield className="text-accent" size={24} />
                  </div>
                  <div>
                    <p className="font-semibold">Cobrança desativada</p>
                    <p className="text-sm text-muted-foreground">
                      Nenhum método de pagamento é necessário para usar esta versão.
                    </p>
                  </div>
                </div>
                <Badge variant="secondary">Livre</Badge>
              </div>
            </CardContent>
          </Card>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Histórico de Pagamentos</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="flex items-center gap-3 text-sm text-muted-foreground">
              <CheckCircle className="text-success" size={20} />
              <span>Não há cobranças registradas.</span>
            </div>
          </CardContent>
        </Card>
      </div>
    </Layout>
  );
}
